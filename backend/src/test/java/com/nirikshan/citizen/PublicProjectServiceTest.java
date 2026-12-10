package com.nirikshan.citizen;

import com.nirikshan.citizen.dto.CitizenDtos.PublicProjectSummaryDto;
import com.nirikshan.citizen.repository.AssetHandoverInformationRepository;
import com.nirikshan.citizen.repository.ProjectPublicVerificationRepository;
import com.nirikshan.citizen.service.PublicProjectService;
import com.nirikshan.entity.EvidenceRecord;
import com.nirikshan.entity.Project;
import com.nirikshan.entity.ProjectPhoto;
import com.nirikshan.repository.FieldInspectionReportRepository;
import com.nirikshan.repository.ProjectPhotoRepository;
import com.nirikshan.repository.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicProjectServiceTest {

    @Mock private ProjectRepository projectRepository;
    @Mock private ProjectPhotoRepository photoRepository;
    @Mock private FieldInspectionReportRepository inspectionRepository;
    @Mock private ProjectPublicVerificationRepository verificationRepository;
    @Mock private AssetHandoverInformationRepository handoverRepository;

    private PublicProjectService service;

    @BeforeEach
    void setUp() {
        service = new PublicProjectService(
                projectRepository, photoRepository, inspectionRepository,
                verificationRepository, handoverRepository
        );
    }

    @Test
    void paymentReleaseDoesNotClaimFieldVerificationAndMissingGpsIsHonest() {
        UUID projectId = UUID.randomUUID();
        Project p = new Project();
        p.setId(projectId);
        p.setWorkCode("MPLADS-2024-VNS-001");
        p.setTitle("CC Road Construction");
        p.setWorkCategory("ROADS");
        p.setState("Uttar Pradesh");
        p.setDistrict("Varanasi");
        p.setSanctionedAmount(new BigDecimal("1500000.00"));
        p.setCumulativeExpenditure(new BigDecimal("1100000.00"));
        p.setReportedPhysicalProgressPct(new BigDecimal("75.00"));
        p.setStatus("IN_PROGRESS");

        EvidenceRecord er = new EvidenceRecord();
        er.setVerificationStatus("PUBLIC_APPROVED");
        er.setDocumentReferenceUri("vault://photos/road.jpg");
        ProjectPhoto photo = new ProjectPhoto();
        photo.setId(UUID.randomUUID());
        photo.setEvidenceRecord(er);
        photo.setClaimedConstructionStage("DURING");

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(p));
        when(verificationRepository.findByProjectId(projectId)).thenReturn(Optional.empty());
        when(inspectionRepository.findByProjectIdOrderByInspectionDateDesc(projectId)).thenReturn(List.of());
        when(handoverRepository.findByProjectId(projectId)).thenReturn(Optional.empty());
        when(photoRepository.findByProjectId(projectId)).thenReturn(List.of(photo));

        PublicProjectSummaryDto dto = service.getPublicProject(projectId);

        assertEquals("PAYMENT_RELEASED", dto.publicVerification().verificationLabel());
        assertEquals(1, dto.photos().size());
        assertFalse(dto.photos().get(0).exifGpsAvailable());
        assertEquals("GPS metadata unavailable", dto.photos().get(0).metadataReliabilityNote());
    }
}
