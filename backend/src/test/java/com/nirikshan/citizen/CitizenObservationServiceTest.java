package com.nirikshan.citizen;

import com.nirikshan.audit.AuditService;
import com.nirikshan.citizen.dto.CitizenDtos.*;
import com.nirikshan.citizen.entity.CitizenObservation;
import com.nirikshan.citizen.repository.CitizenObservationRepository;
import com.nirikshan.citizen.repository.ObservationAttachmentRepository;
import com.nirikshan.citizen.service.CitizenObservationService;
import com.nirikshan.entity.Project;
import com.nirikshan.evidence.FileValidationService;
import com.nirikshan.evidence.LocalStorageService;
import com.nirikshan.repository.ProjectRepository;
import com.nirikshan.security.ProjectSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CitizenObservationServiceTest {

    @Mock private CitizenObservationRepository observationRepository;
    @Mock private ObservationAttachmentRepository attachmentRepository;
    @Mock private ProjectRepository projectRepository;
    @Mock private FileValidationService fileValidationService;
    @Mock private LocalStorageService localStorageService;
    @Mock private AuditService auditService;

    private CitizenObservationService service;

    @BeforeEach
    void setUp() {
        service = new CitizenObservationService(
                observationRepository, attachmentRepository, projectRepository,
                fileValidationService, localStorageService, auditService
        );
    }

    @Test
    void submitObservationUsesSeparateObsReferenceAndRoutesToReviewer() {
        UUID projectId = UUID.randomUUID();
        Project project = new Project();
        project.setId(projectId);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(observationRepository.save(any())).thenAnswer(inv -> {
            CitizenObservation obs = inv.getArgument(0);
            obs.setId(UUID.randomUUID());
            return obs;
        });

        ObservationCreationResponse resp = service.submitObservation(
                new CreateCitizenObservationDto(projectId, "INFO_BOARD_MISSING",
                        "No MPLADS display board is visible at the site entrance.", "9999999999")
        );

        assertTrue(resp.referenceId().startsWith("OBS-"));
        assertEquals("ROUTED_TO_REVIEWER", resp.status());
        assertEquals("PENDING_MODERATION", resp.moderationStatus());
        verify(auditService).recordEvent(any(), any(), any(), any(), eq("SUBMIT_GROUND_OBSERVATION"), any(), any(), any(), any(), any());
    }

    @Test
    void crossDistrictObservationReviewIsDenied() {
        UUID obsId = UUID.randomUUID();
        UUID projId = UUID.randomUUID();
        CitizenObservation obs = new CitizenObservation();
        obs.setId(obsId);
        obs.setProjectId(projId);

        Project project = new Project();
        project.setId(projId);
        project.setState("Uttar Pradesh");
        project.setDistrict("Gorakhpur");

        when(observationRepository.findById(obsId)).thenReturn(Optional.of(obs));
        when(projectRepository.findById(projId)).thenReturn(Optional.of(project));

        ProjectSecurityService.UserGeographicScope varanasiScope =
                new ProjectSecurityService.UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true);

        assertThrows(AccessDeniedException.class,
                () -> service.reviewObservation(obsId, varanasiScope, "reviewer-vns",
                        new ObservationReviewDecisionDto("RESOLVED", "APPROVED_FOR_REVIEW", "Checked")));
    }
}
