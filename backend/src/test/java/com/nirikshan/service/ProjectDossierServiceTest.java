package com.nirikshan.service;

import com.nirikshan.client.dto.HistoricalAssessmentResponse;
import com.nirikshan.dto.*;
import com.nirikshan.entity.*;
import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.mapper.AssessmentResponseMapper;
import com.nirikshan.mapper.ProjectDossierMapper;
import com.nirikshan.repository.*;
import com.nirikshan.security.ProjectSecurityService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectDossierServiceTest {

    @Mock
    private ProjectRepository projectRepository;
    @Mock
    private SanctionOrderRepository sanctionOrderRepository;
    @Mock
    private MeasurementBookRepository measurementBookRepository;
    @Mock
    private MbEntryRepository mbEntryRepository;
    @Mock
    private MilestoneBillRepository milestoneBillRepository;
    @Mock
    private BillItemRepository billItemRepository;
    @Mock
    private BillMbItemMappingRepository billMbItemMappingRepository;
    @Mock
    private PaymentVoucherRepository paymentVoucherRepository;
    @Mock
    private WorkOrderRepository workOrderRepository;
    @Mock
    private ContractorRecordRepository contractorRecordRepository;
    @Mock
    private ContractorPerformanceObservationRepository contractorObservationRepository;
    @Mock
    private FieldInspectionReportRepository fieldInspectionReportRepository;
    @Mock
    private ProjectPhotoRepository projectPhotoRepository;
    @Mock
    private EvidenceRecordRepository evidenceRecordRepository;
    @Mock
    private ProjectRiskAssessmentRepository assessmentRepository;
    @Mock
    private ProjectSecurityService securityService;
    @Mock
    private ProjectDossierMapper dossierMapper;
    @Mock
    private AssessmentResponseMapper assessmentResponseMapper;

    @InjectMocks
    private ProjectDossierService projectDossierService;

    private UUID projectId;
    private Project project;
    private Authentication auth;

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID();
        project = new Project();
        project.setId(projectId);
        project.setWorkCode("MPLADS-TEST-001");
        project.setTitle("Community Center Construction");
        project.setDistrict("Varanasi");
        project.setState("Uttar Pradesh");
        project.setSanctionedAmount(new BigDecimal("5000000.00"));
        project.setCumulativeExpenditure(new BigDecimal("1500000.00"));
        project.setStatus("IN_PROGRESS");
        project.setCreatedAt(OffsetDateTime.now());

        auth = mock(Authentication.class);
    }

    @Test
    @DisplayName("listProjects applies scope filtering and enriches with latest risk assessment")
    void testListProjects_WithScopeAndRisk() {
        when(securityService.resolveCallerScope(auth))
                .thenReturn(new ProjectSecurityService.UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true));

        Page<Project> projectPage = new PageImpl<>(List.of(project));
        when(projectRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(projectPage);

        ProjectRiskAssessment assessment = new ProjectRiskAssessment();
        assessment.setId(UUID.randomUUID());
        assessment.setProject(project);
        assessment.setVerificationPriorityScore(new BigDecimal("68.50"));
        assessment.setPriorityLevel("HIGH");
        assessment.setDataCompletenessIndex(new BigDecimal("0.850"));
        assessment.setAssessmentTimestamp(OffsetDateTime.now());

        when(assessmentRepository.findByProjectIdInOrderByAssessmentTimestampDescIdDesc(any()))
                .thenReturn(List.of(assessment));

        ProjectSummaryDto summaryDto = new ProjectSummaryDto(
                projectId,
                "MPLADS-TEST-001",
                "Community Center Construction",
                "Community Infrastructure",
                "Varanasi",
                "Uttar Pradesh",
                "Kashi",
                "Sadar",
                new BigDecimal("5000000.00"),
                new BigDecimal("5000000.00"),
                new BigDecimal("1500000.00"),
                new BigDecimal("30.00"),
                "IN_PROGRESS",
                null,
                null,
                null,
                25.3176,
                82.9739,
                new LatestAssessmentSummaryDto(68.50, "HIGH", 0.850, "COMPLETE_EVALUATION", OffsetDateTime.now(), "v1")
        );
        when(dossierMapper.toSummaryDto(eq(project), any())).thenReturn(summaryDto);

        ProjectPageResponse<ProjectSummaryDto> response = projectDossierService.listProjects(
                0, 10, null, null, null, null, null, null, auth
        );

        assertThat(response).isNotNull();
        assertThat(response.totalElements()).isEqualTo(1);
        assertThat(response.content()).hasSize(1);
        ProjectSummaryDto summary = response.content().get(0);
        assertThat(summary.id()).isEqualTo(projectId);
        assertThat(summary.workCode()).isEqualTo("MPLADS-TEST-001");
        assertThat(summary.latestAssessment()).isNotNull();
        assertThat(summary.latestAssessment().verificationPriorityScore()).isEqualTo(68.50);
        assertThat(summary.latestAssessment().priorityLevel()).isEqualTo("HIGH");
    }

    @Test
    @DisplayName("listProjects throws AccessDeniedException when caller requests out-of-scope district")
    void testListProjects_OutOfScopeDistrict() {
        when(securityService.resolveCallerScope(auth))
                .thenReturn(new ProjectSecurityService.UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true));

        assertThatThrownBy(() -> projectDossierService.listProjects(
                0, 10, null, "Gorakhpur", null, null, null, null, auth
        ))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("requested district outside authorized jurisdiction");
    }

    @Test
    @DisplayName("getProjectDossier returns full dossier when project exists and caller has access")
    void testGetProjectDossier_Success() {
        when(securityService.canAccessProject(auth, projectId)).thenReturn(true);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));

        ProjectMasterDto masterDto = new ProjectMasterDto(
                projectId, "MPLADS-TEST-001", "Community Center", "Desc", "Infra",
                "Varanasi", "Uttar Pradesh", "Village", "Block", null,
                null, new BigDecimal("5000000.00"), null, null, "IN_PROGRESS",
                null, null, null, null, null, null, null, null, null, null, null,
                OffsetDateTime.now(), OffsetDateTime.now()
        );
        when(dossierMapper.toMasterDto(project)).thenReturn(masterDto);

        when(sanctionOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(measurementBookRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(workOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(fieldInspectionReportRepository.findByProjectIdOrderByInspectionDateDesc(projectId)).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(evidenceRecordRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(assessmentRepository.findTopByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId))
                .thenReturn(Optional.empty());

        ProjectDossierDto dossier = projectDossierService.getProjectDossier(projectId, auth);

        assertThat(dossier).isNotNull();
        assertThat(dossier.project().id()).isEqualTo(projectId);
        assertThat(dossier.project().workCode()).isEqualTo("MPLADS-TEST-001");
        assertThat(dossier.financials()).isNotNull();
        assertThat(dossier.measurementBooks()).isEmpty();
        assertThat(dossier.workOrders()).isEmpty();
        assertThat(dossier.inspections()).isEmpty();
        assertThat(dossier.evidence()).isNotNull();
    }

    @Test
    @DisplayName("getProjectDossier throws AccessDeniedException if caller cannot access project")
    void testGetProjectDossier_AccessDenied() {
        when(securityService.canAccessProject(auth, projectId)).thenReturn(false);

        assertThatThrownBy(() -> projectDossierService.getProjectDossier(projectId, auth))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("outside authorized geographical jurisdiction");
    }

    @Test
    @DisplayName("getProjectDossier throws ProjectNotFoundException if project does not exist")
    void testGetProjectDossier_NotFound() {
        when(securityService.canAccessProject(auth, projectId)).thenReturn(true);
        when(projectRepository.findById(projectId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> projectDossierService.getProjectDossier(projectId, auth))
                .isInstanceOf(ProjectNotFoundException.class);
    }

    @Test
    @DisplayName("getProjectFinancials returns financial totals and lists")
    void testGetFinancials() {
        when(securityService.canAccessProject(auth, projectId)).thenReturn(true);
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(project));
        when(sanctionOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());

        ProjectFinancialsDto financials = projectDossierService.getProjectFinancials(projectId, auth);

        assertThat(financials).isNotNull();
        assertThat(financials.sanctionedAmount()).isEqualByComparingTo("5000000.00");
        assertThat(financials.cumulativeExpenditure()).isEqualByComparingTo("1500000.00");
    }

    @Test
    @DisplayName("getContractorDetail returns contractor record with active projects count")
    void testGetContractorDetail() {
        UUID contractorId = UUID.randomUUID();
        ContractorRecord contractor = new ContractorRecord();
        contractor.setId(contractorId);
        contractor.setReportedName("ABC Infra Works");
        contractor.setRegistrationGrade("CLASS_A");

        when(securityService.resolveCallerScope(auth))
                .thenReturn(new ProjectSecurityService.UserGeographicScope(true, null, null, "ROLE_NIRIKSHAN_ADMIN", true));
        when(contractorRecordRepository.findById(contractorId)).thenReturn(Optional.of(contractor));
        when(workOrderRepository.findByContractorIdWithProject(contractorId)).thenReturn(Collections.emptyList());
        when(contractorObservationRepository.findByContractorIdWithProject(contractorId)).thenReturn(Collections.emptyList());

        ContractorDetailDto detail = projectDossierService.getContractorDetail(contractorId, auth);

        assertThat(detail).isNotNull();
        assertThat(detail.id()).isEqualTo(contractorId);
        assertThat(detail.reportedName()).isEqualTo("ABC Infra Works");
        assertThat(detail.activeProjectsCount()).isEqualTo(0);
        assertThat(detail.workOrders()).isEmpty();
        assertThat(detail.observations()).isEmpty();
    }

    @Test
    @DisplayName("getAnalyticsSummary aggregates counts and risk distributions")
    void testGetAnalyticsSummary() {
        when(securityService.resolveCallerScope(auth))
                .thenReturn(new ProjectSecurityService.UserGeographicScope(true, null, null, "ROLE_NIRIKSHAN_ADMIN", true));

        when(projectRepository.findAll()).thenReturn(List.of(project));

        ProjectRiskAssessment assessment = new ProjectRiskAssessment();
        assessment.setProject(project);
        assessment.setPriorityLevel("CRITICAL");
        assessment.setCompletenessStatus("COMPLETE_EVALUATION");
        assessment.setDataCompletenessIndex(new BigDecimal("0.750"));
        when(assessmentRepository.findByProjectIdInOrderByAssessmentTimestampDescIdDesc(any()))
                .thenReturn(List.of(assessment));

        AnalyticsSummaryDto summary = projectDossierService.getAnalyticsSummary(auth);

        assertThat(summary).isNotNull();
        assertThat(summary.totalProjects()).isEqualTo(1L);
        assertThat(summary.riskDistribution()).containsEntry("CRITICAL", 1L);
    }
}
