package com.nirikshan.citizen;

import com.nirikshan.audit.AuditService;
import com.nirikshan.citizen.dto.CitizenDtos.*;
import com.nirikshan.citizen.entity.CitizenDevelopmentRequest;
import com.nirikshan.citizen.entity.RequestStatusHistory;
import com.nirikshan.citizen.repository.*;
import com.nirikshan.citizen.service.JanAavashyaktaService;
import com.nirikshan.evidence.FileValidationService;
import com.nirikshan.evidence.LocalStorageService;
import com.nirikshan.security.ProjectSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JanAavashyaktaServiceTest {

    @Mock private CitizenDevelopmentRequestRepository requestRepository;
    @Mock private RequestAttachmentRepository attachmentRepository;
    @Mock private RequestSupportRepository supportRepository;
    @Mock private RequestStatusHistoryRepository historyRepository;
    @Mock private RequestReviewRepository reviewRepository;
    @Mock private RequestVerificationRepository verificationRepository;
    @Mock private FileValidationService fileValidationService;
    @Mock private LocalStorageService localStorageService;
    @Mock private AuditService auditService;

    private JanAavashyaktaService service;

    @BeforeEach
    void setUp() {
        service = new JanAavashyaktaService(
                requestRepository, attachmentRepository, supportRepository,
                historyRepository, reviewRepository, verificationRepository,
                fileValidationService, localStorageService, auditService
        );
    }

    @Test
    void createRequestGeneratesUniqueReferenceAndTrackingToken() {
        when(requestRepository.save(any())).thenAnswer(inv -> {
            CitizenDevelopmentRequest r = inv.getArgument(0);
            r.setId(UUID.randomUUID());
            return r;
        });

        CreateCitizenRequestDto dto = new CreateCitizenRequestDto(
                "Solar Handpump for Rampur", "DRINKING_WATER", "Uttar Pradesh", "Varanasi",
                "Baragaon", "Rampur", "Rampur",
                "Village requires clean drinking water facility near primary school.",
                "Existing handpump has dried up during summer.", 350,
                null, null, "Private Citizen Name", "9999999999", true
        );

        CitizenRequestCreationResponse resp = service.createRequest(dto);

        assertTrue(resp.referenceId().startsWith("JA-"));
        assertNotNull(resp.trackingToken());
        assertEquals("SUBMITTED", resp.status());
        assertEquals("PENDING_MODERATION", resp.moderationStatus());
        verify(historyRepository).save(any(RequestStatusHistory.class));
        verify(auditService).recordEvent(any(), any(), any(), any(), eq("CREATE_CITIZEN_REQUEST"), any(), any(), any(), any(), any());
    }

    @Test
    void supportRequestPreventsDuplicateSupport() {
        UUID reqId = UUID.randomUUID();
        CitizenDevelopmentRequest req = new CitizenDevelopmentRequest();
        req.setId(reqId);
        req.setReferenceId("JA-2026-TEST123456");
        req.setModerationStatus("APPROVED_FOR_PUBLIC");
        req.setSupportCount(5);

        when(requestRepository.findByReferenceId("JA-2026-TEST123456")).thenReturn(Optional.of(req));
        when(supportRepository.existsByRequestIdAndSupporterFingerprintHash(eq(reqId), any())).thenReturn(true);

        SupportResponseDto resp = service.supportRequest("JA-2026-TEST123456", "same-supporter");

        assertTrue(resp.alreadySupported());
        assertEquals(5, resp.supportCount());
        verify(supportRepository, never()).save(any());
    }

    @Test
    void trackRequestRejectsInvalidToken() {
        CitizenDevelopmentRequest req = new CitizenDevelopmentRequest();
        req.setId(UUID.randomUUID());
        req.setReferenceId("JA-2026-TRACK12345");
        req.setTrackingTokenHash("differenthash");

        when(requestRepository.findByReferenceId("JA-2026-TRACK12345")).thenReturn(Optional.of(req));

        assertThrows(AccessDeniedException.class,
                () -> service.trackRequest("JA-2026-TRACK12345", "wrong-token"));
    }

    @Test
    void crossDistrictReviewerIsDenied() {
        UUID reqId = UUID.randomUUID();
        CitizenDevelopmentRequest req = new CitizenDevelopmentRequest();
        req.setId(reqId);
        req.setState("Uttar Pradesh");
        req.setDistrict("Gorakhpur");

        when(requestRepository.findById(reqId)).thenReturn(Optional.of(req));

        ProjectSecurityService.UserGeographicScope varanasiScope =
                new ProjectSecurityService.UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true);

        ReviewerDecisionDto decision = new ReviewerDecisionDto(
                "INITIAL_REVIEW", "APPROVED_FOR_PUBLIC", null, "Valid request", null, null
        );

        assertThrows(AccessDeniedException.class,
                () -> service.reviewRequest(reqId, varanasiScope, "reviewer-vns", decision));
    }

    @Test
    void reviewerCanAcceptForConsiderationWithoutCreatingSanction() {
        UUID reqId = UUID.randomUUID();
        CitizenDevelopmentRequest req = new CitizenDevelopmentRequest();
        req.setId(reqId);
        req.setReferenceId("JA-2026-VNS0000001");
        req.setTitle("Community Hall");
        req.setCategory("COMMUNITY_BUILDINGS");
        req.setState("Uttar Pradesh");
        req.setDistrict("Varanasi");
        req.setVillageLocality("Harhua");
        req.setDescription("Need community hall.");
        req.setReasonForNeed("Public gatherings.");
        req.setStatus("SUBMITTED");

        when(requestRepository.findById(reqId)).thenReturn(Optional.of(req));
        when(requestRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(attachmentRepository.findByRequestId(reqId)).thenReturn(List.of());
        when(historyRepository.findByRequestIdOrderByChangedAtDesc(reqId)).thenReturn(List.of());

        ProjectSecurityService.UserGeographicScope varanasiScope =
                new ProjectSecurityService.UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true);

        PublicRequestDto updated = service.reviewRequest(reqId, varanasiScope, "reviewer-vns",
                new ReviewerDecisionDto("ACCEPTED_FOR_FURTHER_CONSIDERATION", "APPROVED_FOR_PUBLIC",
                        "POTENTIALLY_ELIGIBLE", "Meets initial checklist", null, "District Authority"));

        assertEquals("ACCEPTED_FOR_FURTHER_CONSIDERATION", updated.status());
        assertNull(updated.officialSanctionOrderId());
        assertNull(updated.linkedProjectId());
        verify(reviewRepository).save(any());
        verify(historyRepository).save(any());
    }
}
