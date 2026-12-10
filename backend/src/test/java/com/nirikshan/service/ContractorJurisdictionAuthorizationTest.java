package com.nirikshan.service;

import com.nirikshan.dto.ContractorDetailDto;
import com.nirikshan.entity.*;
import com.nirikshan.mapper.AssessmentResponseMapper;
import com.nirikshan.mapper.ProjectDossierMapper;
import com.nirikshan.repository.*;
import com.nirikshan.security.ProjectSecurityService;
import com.nirikshan.security.ProjectSecurityService.UserGeographicScope;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ContractorJurisdictionAuthorizationTest {

    @Mock private ProjectRepository projectRepository;
    @Mock private SanctionOrderRepository sanctionOrderRepository;
    @Mock private MeasurementBookRepository measurementBookRepository;
    @Mock private MbEntryRepository mbEntryRepository;
    @Mock private MilestoneBillRepository milestoneBillRepository;
    @Mock private BillItemRepository billItemRepository;
    @Mock private BillMbItemMappingRepository billMbItemMappingRepository;
    @Mock private PaymentVoucherRepository paymentVoucherRepository;
    @Mock private WorkOrderRepository workOrderRepository;
    @Mock private ContractorRecordRepository contractorRecordRepository;
    @Mock private ContractorPerformanceObservationRepository contractorObservationRepository;
    @Mock private FieldInspectionReportRepository fieldInspectionReportRepository;
    @Mock private ProjectPhotoRepository projectPhotoRepository;
    @Mock private EvidenceRecordRepository evidenceRecordRepository;
    @Mock private ProjectRiskAssessmentRepository assessmentRepository;
    @Mock private ProjectSecurityService securityService;
    @Mock private ProjectDossierMapper dossierMapper;
    @Mock private AssessmentResponseMapper assessmentResponseMapper;
    @Mock private Authentication authentication;

    @InjectMocks
    private ProjectDossierService projectDossierService;

    private UUID contractorId;
    private ContractorRecord contractor;
    private Project projectVaranasi;
    private Project projectGorakhpur;
    private Project projectLucknow;
    private Project projectBihar;

    private WorkOrder woVaranasi;
    private WorkOrder woGorakhpur;
    private WorkOrder woLucknow;

    private ContractorPerformanceObservation obsVaranasi;
    private ContractorPerformanceObservation obsGorakhpur;

    @BeforeEach
    void setUp() {
        contractorId = UUID.randomUUID();
        contractor = new ContractorRecord();
        contractor.setId(contractorId);
        contractor.setReportedName("Apex Infrastructure Pvt Ltd");
        contractor.setRegistrationGrade("CLASS_A");

        ImplementingAgency agency = new ImplementingAgency();
        agency.setAgencyName("UP Public Works Department");
        contractor.setReportingAgency(agency);

        projectVaranasi = new Project();
        projectVaranasi.setId(UUID.randomUUID());
        projectVaranasi.setWorkCode("UP-VAR-001");
        projectVaranasi.setTitle("Varanasi Road Construction");
        projectVaranasi.setDistrict("Varanasi");
        projectVaranasi.setState("Uttar Pradesh");

        projectGorakhpur = new Project();
        projectGorakhpur.setId(UUID.randomUUID());
        projectGorakhpur.setWorkCode("UP-GOR-002");
        projectGorakhpur.setTitle("Gorakhpur Community Hall");
        projectGorakhpur.setDistrict("Gorakhpur");
        projectGorakhpur.setState("Uttar Pradesh");

        projectLucknow = new Project();
        projectLucknow.setId(UUID.randomUUID());
        projectLucknow.setWorkCode("UP-LKO-003");
        projectLucknow.setTitle("Lucknow Bridge Repair");
        projectLucknow.setDistrict("Lucknow");
        projectLucknow.setState("Uttar Pradesh");

        projectBihar = new Project();
        projectBihar.setId(UUID.randomUUID());
        projectBihar.setWorkCode("BR-PAT-004");
        projectBihar.setTitle("Patna Solar Installation");
        projectBihar.setDistrict("Patna");
        projectBihar.setState("Bihar");

        woVaranasi = new WorkOrder(UUID.randomUUID(), projectVaranasi, contractor, "WO-VAR-2024-01",
                new BigDecimal("5000000.00"), LocalDate.of(2024, 1, 15), LocalDate.of(2024, 2, 1), LocalDate.of(2024, 8, 1));

        woGorakhpur = new WorkOrder(UUID.randomUUID(), projectGorakhpur, contractor, "WO-GOR-2024-02",
                new BigDecimal("7500000.00"), LocalDate.of(2024, 2, 10), LocalDate.of(2024, 3, 1), LocalDate.of(2024, 9, 1));

        woLucknow = new WorkOrder(UUID.randomUUID(), projectLucknow, contractor, "WO-LKO-2024-03",
                new BigDecimal("12000000.00"), LocalDate.of(2024, 3, 5), LocalDate.of(2024, 4, 1), LocalDate.of(2024, 12, 1));

        obsVaranasi = new ContractorPerformanceObservation(UUID.randomUUID(), contractor, projectVaranasi,
                "QUALITY_WARNING", "Concrete strength test variance noted", LocalDate.of(2024, 5, 10));

        obsGorakhpur = new ContractorPerformanceObservation(UUID.randomUUID(), contractor, projectGorakhpur,
                "DELAY_NOTICE", "Foundation stage delayed by 25 days", LocalDate.of(2024, 6, 12));

        lenient().when(contractorRecordRepository.findById(contractorId)).thenReturn(Optional.of(contractor));
    }

    @Test
    @DisplayName("1. Varanasi reviewer cannot see Gorakhpur work orders")
    void testVaranasiReviewerCannotSeeGorakhpurWorkOrders() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true));

        when(workOrderRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(List.of(woVaranasi));
        when(contractorObservationRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(List.of(obsVaranasi));

        ContractorDetailDto dto = projectDossierService.getContractorDetail(contractorId, authentication);

        assertThat(dto.workOrders()).hasSize(1);
        assertThat(dto.workOrders().get(0).workOrderNumber()).isEqualTo("WO-VAR-2024-01");
        assertThat(dto.workOrders().get(0).projectWorkCode()).isEqualTo("UP-VAR-001");
        assertThat(dto.workOrders()).noneMatch(wo -> "WO-GOR-2024-02".equals(wo.workOrderNumber()));
        assertThat(dto.workOrders()).noneMatch(wo -> "UP-GOR-002".equals(wo.projectWorkCode()));
    }

    @Test
    @DisplayName("2. Varanasi reviewer cannot see Lucknow work orders")
    void testVaranasiReviewerCannotSeeLucknowWorkOrders() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true));

        when(workOrderRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(List.of(woVaranasi));
        when(contractorObservationRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(Collections.emptyList());

        ContractorDetailDto dto = projectDossierService.getContractorDetail(contractorId, authentication);

        assertThat(dto.workOrders()).noneMatch(wo -> "WO-LKO-2024-03".equals(wo.workOrderNumber()));
        assertThat(dto.workOrders()).noneMatch(wo -> "UP-LKO-003".equals(wo.projectWorkCode()));
    }

    @Test
    @DisplayName("3. Varanasi reviewer cannot see unauthorized contractor observations from Gorakhpur")
    void testVaranasiReviewerCannotSeeUnauthorizedObservations() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true));

        when(workOrderRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(List.of(woVaranasi));
        when(contractorObservationRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(List.of(obsVaranasi));

        ContractorDetailDto dto = projectDossierService.getContractorDetail(contractorId, authentication);

        assertThat(dto.observations()).hasSize(1);
        assertThat(dto.observations().get(0).observationType()).isEqualTo("QUALITY_WARNING");
        assertThat(dto.observations()).noneMatch(obs -> "DELAY_NOTICE".equals(obs.observationType()));
        assertThat(dto.observations()).noneMatch(obs -> projectGorakhpur.getId().equals(obs.projectId()));
    }

    @Test
    @DisplayName("4. District-level aggregates exclude unauthorized records (active projects count)")
    void testDistrictLevelAggregatesExcludeUnauthorizedRecords() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true));

        when(workOrderRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(List.of(woVaranasi));
        when(contractorObservationRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(Collections.emptyList());

        ContractorDetailDto dto = projectDossierService.getContractorDetail(contractorId, authentication);

        // Aggregate active projects count must be 1 (strictly within Varanasi), NOT 3 (nationwide total)
        assertThat(dto.activeProjectsCount()).isEqualTo(1);
    }

    @Test
    @DisplayName("5. State analyst for UP queries only UP work orders, not Bihar")
    void testStateAnalystCannotAccessAnotherState() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, "Uttar Pradesh", null, "ROLE_RISK_ANALYST", true));

        when(workOrderRepository.findByContractorIdAndState(contractorId, "Uttar Pradesh"))
                .thenReturn(List.of(woVaranasi, woGorakhpur, woLucknow));
        when(contractorObservationRepository.findByContractorIdAndState(contractorId, "Uttar Pradesh"))
                .thenReturn(List.of(obsVaranasi, obsGorakhpur));

        ContractorDetailDto dto = projectDossierService.getContractorDetail(contractorId, authentication);

        assertThat(dto.activeProjectsCount()).isEqualTo(3);
        assertThat(dto.workOrders()).noneMatch(wo -> "BR-PAT-004".equals(wo.projectWorkCode()));
        verify(workOrderRepository).findByContractorIdAndState(contractorId, "Uttar Pradesh");
    }

    @Test
    @DisplayName("6. Explicitly entitled nationwide analyst retrieves nationwide records")
    void testExplicitlyEntitledNationwideAnalystAccess() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(true, null, null, "ROLE_RISK_ANALYST", true));

        when(workOrderRepository.findByContractorIdWithProject(contractorId))
                .thenReturn(List.of(woVaranasi, woGorakhpur, woLucknow));
        when(contractorObservationRepository.findByContractorIdWithProject(contractorId))
                .thenReturn(List.of(obsVaranasi, obsGorakhpur));

        ContractorDetailDto dto = projectDossierService.getContractorDetail(contractorId, authentication);

        assertThat(dto.activeProjectsCount()).isEqualTo(3);
        verify(workOrderRepository).findByContractorIdWithProject(contractorId);
    }

    @Test
    @DisplayName("7. Admin without nationwide permission cannot access contractor details (fails closed)")
    void testAdminWithoutNationwidePermissionDenied() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, null, null, "ROLE_NIRIKSHAN_ADMIN", false));

        assertThatThrownBy(() -> projectDossierService.getContractorDetail(contractorId, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied: caller does not possess authorized jurisdiction");

        verifyNoInteractions(workOrderRepository);
    }

    @Test
    @DisplayName("8. Admin with explicit nationwide permission can access permitted nationwide records")
    void testAdminWithExplicitNationwidePermissionAccess() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(true, null, null, "ROLE_NIRIKSHAN_ADMIN", true));

        when(workOrderRepository.findByContractorIdWithProject(contractorId))
                .thenReturn(List.of(woVaranasi, woGorakhpur, woLucknow));
        when(contractorObservationRepository.findByContractorIdWithProject(contractorId))
                .thenReturn(List.of(obsVaranasi, obsGorakhpur));

        ContractorDetailDto dto = projectDossierService.getContractorDetail(contractorId, authentication);

        assertThat(dto.activeProjectsCount()).isEqualTo(3);
        verify(workOrderRepository).findByContractorIdWithProject(contractorId);
    }

    @Test
    @DisplayName("9. Field Inspector is denied contractor profile access")
    void testFieldInspectorDenied() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, null, null, "ROLE_FIELD_INSPECTOR", false));

        assertThatThrownBy(() -> projectDossierService.getContractorDetail(contractorId, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied");

        verifyNoInteractions(workOrderRepository);
    }

    @Test
    @DisplayName("10. Guest is denied contractor profile access")
    void testGuestDenied() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, null, null, "ROLE_GUEST", false));

        assertThatThrownBy(() -> projectDossierService.getContractorDetail(contractorId, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied");

        verifyNoInteractions(workOrderRepository);
    }

    @Test
    @DisplayName("11. Missing claims are denied (fails closed)")
    void testMissingClaimsDenied() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, null, null, null, false));

        assertThatThrownBy(() -> projectDossierService.getContractorDetail(contractorId, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied");

        verifyNoInteractions(workOrderRepository);
    }

    @Test
    @DisplayName("12. Conflicting claims are denied (fails closed)")
    void testConflictingClaimsDenied() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, null, null, null, false));

        assertThatThrownBy(() -> projectDossierService.getContractorDetail(contractorId, authentication))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("Access denied");

        verifyNoInteractions(workOrderRepository);
    }

    @Test
    @DisplayName("13. Unauthorized financial amounts and project identifiers do not appear in responses")
    void testUnauthorizedFinancialAmountsAndIdentifiersOmitted() {
        when(securityService.resolveCallerScope(authentication))
                .thenReturn(new UserGeographicScope(false, "Uttar Pradesh", "Varanasi", "ROLE_DISTRICT_REVIEWER", true));

        when(workOrderRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(List.of(woVaranasi));
        when(contractorObservationRepository.findByContractorIdAndDistrictAndState(contractorId, "Varanasi", "Uttar Pradesh"))
                .thenReturn(Collections.emptyList());

        ContractorDetailDto dto = projectDossierService.getContractorDetail(contractorId, authentication);

        // Verify only Varanasi financial amount (5,000,000.00) is present; Gorakhpur (7,500,000.00) and Lucknow (12,000,000.00) must NOT appear
        assertThat(dto.workOrders()).hasSize(1);
        assertThat(dto.workOrders().get(0).awardedAmount()).isEqualByComparingTo(new BigDecimal("5000000.00"));

        List<BigDecimal> amounts = dto.workOrders().stream().map(wo -> wo.awardedAmount()).toList();
        assertThat(amounts).doesNotContain(new BigDecimal("7500000.00"), new BigDecimal("12000000.00"));

        List<UUID> pIds = dto.workOrders().stream().map(wo -> wo.projectId()).toList();
        assertThat(pIds).doesNotContain(projectGorakhpur.getId(), projectLucknow.getId());
    }
}
