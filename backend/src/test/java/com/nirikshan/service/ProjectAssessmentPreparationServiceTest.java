package com.nirikshan.service;

import com.nirikshan.client.dto.ProjectAssessmentRequest;
import com.nirikshan.entity.*;
import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.mapper.ProjectAssessmentRequestMapper;
import com.nirikshan.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectAssessmentPreparationServiceTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private MeasurementBookRepository measurementBookRepository;

    @Mock
    private MbEntryRepository mbEntryRepository;

    @Mock
    private MilestoneBillRepository milestoneBillRepository;

    @Mock
    private WorkOrderRepository workOrderRepository;

    @Mock
    private ContractorPerformanceObservationRepository contractorObservationRepository;

    @Mock
    private ProjectPhotoRepository projectPhotoRepository;

    @Spy
    private ProjectAssessmentRequestMapper requestMapper = new ProjectAssessmentRequestMapper();

    @InjectMocks
    private ProjectAssessmentPreparationService preparationService;

    private Project sampleProject;
    private UUID projectId;

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID();
        sampleProject = new Project();
        sampleProject.setId(projectId);
        sampleProject.setWorkCode("MPLADS-2024-VNS-001");
        sampleProject.setTitle("Construction of CC Road in Baragaon");
        sampleProject.setWorkCategory("ROADS");
        sampleProject.setDistrict("Varanasi");
        sampleProject.setState("Uttar Pradesh");
        sampleProject.setSanctionedAmount(new BigDecimal("1500000.00"));
        sampleProject.setCumulativeExpenditure(new BigDecimal("1200000.00"));
        sampleProject.setReportedPhysicalProgressPct(new BigDecimal("80.00"));

        Point pt = GEOMETRY_FACTORY.createPoint(new Coordinate(82.8122, 25.4851));
        sampleProject.setLocationGeom(pt);
        sampleProject.setLocationPrecision("EXACT_GPS");
    }

    @Test
    @DisplayName("Verify preparation loads relationships and constructs request within transaction")
    void testPrepareAssessment_ExecutesWithAccessibleRelationships() {
        // 1. Work Order and Contractor relationship
        UUID contractorId = UUID.randomUUID();
        ContractorRecord contractor = new ContractorRecord();
        contractor.setId(contractorId);
        contractor.setReportedName("Shree Ram Constructions");

        WorkOrder workOrder = new WorkOrder();
        workOrder.setId(UUID.randomUUID());
        workOrder.setProject(sampleProject);
        workOrder.setContractor(contractor);
        workOrder.setWorkOrderNumber("WO-2024-001");
        workOrder.setAwardedAmount(new BigDecimal("1450000.00"));
        workOrder.setIssueDate(LocalDate.now().minusMonths(6));

        // 2. Photo and EvidenceRecord relationship
        EvidenceRecord evidenceRecord = new EvidenceRecord();
        evidenceRecord.setId(UUID.randomUUID());
        evidenceRecord.setSourceReferenceId("DOC-SRC-PHOTO-001");

        ProjectPhoto photo = new ProjectPhoto();
        photo.setId(UUID.randomUUID());
        photo.setProject(sampleProject);
        photo.setEvidenceRecord(evidenceRecord);
        photo.setClaimedConstructionStage("STAGE_2_SUBSTRUCTURE");
        photo.setExifLatitude(25.4852);
        photo.setExifLongitude(82.8123);
        photo.setExifCaptureTimestamp(OffsetDateTime.now().minusDays(5));
        photo.setPerceptualHash("a1b2c3d4e5f60718");

        // 3. Measurement Book and Entry
        UUID mbId = UUID.randomUUID();
        MeasurementBook mb = new MeasurementBook();
        mb.setId(mbId);
        mb.setProject(sampleProject);

        MbEntry entry = new MbEntry();
        entry.setId(UUID.randomUUID());
        entry.setMeasurementBook(mb);
        entry.setItemCode("SOR-10.1");
        entry.setNormalizedItemDescription("Cement Concrete M20");
        entry.setClaimedRate(new BigDecimal("4850.00"));
        entry.setTotalQuantity(new BigDecimal("100.0"));
        entry.setUnitOfMeasure("cum");

        // 4. Milestone Bill
        MilestoneBill bill = new MilestoneBill();
        bill.setId(UUID.randomUUID());
        bill.setProject(sampleProject);
        bill.setClaimedAmount(new BigDecimal("300000.00"));
        bill.setClaimedMilestonePct(new BigDecimal("80.00"));
        bill.setSubmissionDate(LocalDate.now().minusDays(10));

        // Stub repositories
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(sampleProject));
        when(measurementBookRepository.findByProjectId(projectId)).thenReturn(List.of(mb));
        when(mbEntryRepository.findByMeasurementBookIdIn(List.of(mbId))).thenReturn(List.of(entry));
        when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(List.of(bill));
        when(workOrderRepository.findByProjectId(projectId)).thenReturn(List.of(workOrder));
        when(contractorObservationRepository.findByContractorId(contractorId)).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByProjectId(projectId)).thenReturn(List.of(photo));
        when(projectRepository.findByDistrictAndState("Varanasi", "Uttar Pradesh")).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(projectId)).thenReturn(Collections.emptyList());

        PreparedAssessmentContext context = preparationService.prepareAssessment(projectId, "TRIGGER_BILL");

        assertNotNull(context);
        assertSame(sampleProject, context.project());

        ProjectAssessmentRequest request = context.request();
        assertNotNull(request);
        assertEquals(projectId, request.assessmentContext().projectId());
        assertEquals("TRIGGER_BILL", request.assessmentContext().triggerType());

        // Verify contractor relationship was mapped
        assertNotNull(request.reportedContractorRecord());
        assertEquals("Shree Ram Constructions", request.reportedContractorRecord().contractorName());

        // Verify photo evidence record relationship was mapped
        assertNotNull(request.photoEvidence());
        assertEquals(1, request.photoEvidence().size());
        assertEquals("DOC-SRC-PHOTO-001", request.photoEvidence().get(0).evidenceRef());

        // Verify cost item was mapped
        assertEquals(1, request.costAnalysisItems().size());
        assertEquals(4850.0, request.costAnalysisItems().get(0).claimedRate());

        verify(projectRepository).findById(projectId);
        verify(workOrderRepository).findByProjectId(projectId);
        verify(projectPhotoRepository).findByProjectId(projectId);
        verify(projectPhotoRepository).findByPerceptualHashIsNotNullAndProjectIdNot(projectId);
        verify(projectPhotoRepository, never()).findAll();
    }

    @Test
    @DisplayName("Verify historical photos are retrieved via scoped query excluding current project")
    void testPrepareAssessment_HistoricalPhotosScopedQuery() {
        UUID otherProjectId = UUID.randomUUID();
        Project otherProject = new Project();
        otherProject.setId(otherProjectId);
        otherProject.setWorkCode("MPLADS-2022-VNS-HIST");

        ProjectPhoto histPhoto = new ProjectPhoto();
        histPhoto.setId(UUID.randomUUID());
        histPhoto.setProject(otherProject);
        histPhoto.setPerceptualHash("fedcba9876543210");
        histPhoto.setClaimedConstructionStage("FINISHING");

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(sampleProject));
        when(measurementBookRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(workOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(projectRepository.findByDistrictAndState("Varanasi", "Uttar Pradesh")).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(projectId)).thenReturn(List.of(histPhoto));

        PreparedAssessmentContext context = preparationService.prepareAssessment(projectId, "SWEEP");

        assertNotNull(context);
        ProjectAssessmentRequest request = context.request();
        assertNotNull(request);
        assertEquals(1, request.historicalPhotoRecords().size());
        assertEquals("fedcba9876543210", request.historicalPhotoRecords().get(0).pHash());
        assertEquals(otherProjectId.toString(), request.historicalPhotoRecords().get(0).projectId());
        assertEquals("MPLADS-2022-VNS-HIST", request.historicalPhotoRecords().get(0).workCode());

        verify(projectPhotoRepository).findByPerceptualHashIsNotNullAndProjectIdNot(projectId);
        verify(projectPhotoRepository, never()).findAll();
    }

    @Test
    @DisplayName("Verify non-existent project throws ProjectNotFoundException")
    void testPrepareAssessment_ProjectNotFoundThrows() {
        UUID unknownId = UUID.randomUUID();
        when(projectRepository.findById(unknownId)).thenReturn(Optional.empty());

        assertThrows(ProjectNotFoundException.class,
                () -> preparationService.prepareAssessment(unknownId, "MANUAL"));

        verifyNoInteractions(workOrderRepository);
        verifyNoInteractions(projectPhotoRepository);
    }

    @Test
    @DisplayName("Verify null project ID throws IllegalArgumentException")
    void testPrepareAssessment_NullProjectIdThrows() {
        assertThrows(IllegalArgumentException.class,
                () -> preparationService.prepareAssessment(null, "MANUAL"));
        verifyNoInteractions(projectRepository);
    }

    @Test
    @DisplayName("Verify multiple measurement books are bulk-fetched via findByMeasurementBookIdIn without N+1 queries")
    void testPrepareAssessment_MultipleMeasurementBooks_BulkFetchedWithoutNPlusOne() {
        UUID mb1Id = UUID.randomUUID();
        UUID mb2Id = UUID.randomUUID();
        UUID mb3Id = UUID.randomUUID();

        MeasurementBook mb1 = new MeasurementBook();
        mb1.setId(mb1Id);
        mb1.setProject(sampleProject);
        mb1.setMbNumber("MB-2024-001");

        MeasurementBook mb2 = new MeasurementBook();
        mb2.setId(mb2Id);
        mb2.setProject(sampleProject);
        mb2.setMbNumber("MB-2024-002");

        MeasurementBook mb3 = new MeasurementBook();
        mb3.setId(mb3Id);
        mb3.setProject(sampleProject);
        mb3.setMbNumber("MB-2024-003");

        MbEntry e1 = new MbEntry();
        e1.setId(UUID.randomUUID());
        e1.setMeasurementBook(mb1);
        e1.setItemCode("ITEM-01");
        e1.setNormalizedItemDescription("Earthwork excavation");
        e1.setTotalQuantity(new BigDecimal("50.0"));
        e1.setClaimedRate(new BigDecimal("200.00"));

        MbEntry e2 = new MbEntry();
        e2.setId(UUID.randomUUID());
        e2.setMeasurementBook(mb2);
        e2.setItemCode("ITEM-02");
        e2.setNormalizedItemDescription("Reinforced cement concrete");
        e2.setTotalQuantity(new BigDecimal("30.0"));
        e2.setClaimedRate(new BigDecimal("5500.00"));

        MbEntry e3 = new MbEntry();
        e3.setId(UUID.randomUUID());
        e3.setMeasurementBook(mb3);
        e3.setItemCode("ITEM-03");
        e3.setNormalizedItemDescription("Steel reinforcement");
        e3.setTotalQuantity(new BigDecimal("15.0"));
        e3.setClaimedRate(new BigDecimal("75.00"));

        List<UUID> expectedMbIds = List.of(mb1Id, mb2Id, mb3Id);

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(sampleProject));
        when(measurementBookRepository.findByProjectId(projectId)).thenReturn(List.of(mb1, mb2, mb3));
        when(mbEntryRepository.findByMeasurementBookIdIn(expectedMbIds)).thenReturn(List.of(e1, e2, e3));
        when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(workOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(projectRepository.findByDistrictAndState("Varanasi", "Uttar Pradesh")).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(projectId)).thenReturn(Collections.emptyList());

        PreparedAssessmentContext context = preparationService.prepareAssessment(projectId, "TRIGGER_BILL");

        assertNotNull(context);
        ProjectAssessmentRequest request = context.request();
        assertNotNull(request);
        assertEquals(3, request.costAnalysisItems().size());
        assertEquals("ITEM-01", request.costAnalysisItems().get(0).sorItemCode());
        assertEquals("ITEM-02", request.costAnalysisItems().get(1).sorItemCode());
        assertEquals("ITEM-03", request.costAnalysisItems().get(2).sorItemCode());

        // Verify bulk query was called once with all 3 MB IDs, and singular findByMeasurementBookId was never called
        verify(mbEntryRepository, times(1)).findByMeasurementBookIdIn(expectedMbIds);
        verify(mbEntryRepository, never()).findByMeasurementBookId(any());
    }

    @Test
    @DisplayName("Verify historical photos bounded retrieval uses Pageable when limit is configured")
    void testPrepareAssessment_HistoricalPhotos_BoundedQueryWhenLimitConfigured() {
        try {
            preparationService.setHistoricalPhotosLimit(25);

            UUID candProjectId = UUID.randomUUID();
            Project candProject = new Project();
            candProject.setId(candProjectId);
            candProject.setWorkCode("MPLADS-2023-VNS-CAND");

            ProjectPhoto boundedPhoto = new ProjectPhoto();
            boundedPhoto.setId(UUID.randomUUID());
            boundedPhoto.setProject(candProject);
            boundedPhoto.setPerceptualHash("1122334455667788");
            boundedPhoto.setClaimedConstructionStage("STAGE_3_SUPERSTRUCTURE");

            when(projectRepository.findById(projectId)).thenReturn(Optional.of(sampleProject));
            when(measurementBookRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(workOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(projectPhotoRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(projectRepository.findByDistrictAndState("Varanasi", "Uttar Pradesh")).thenReturn(Collections.emptyList());
            when(projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(eq(projectId), any(Pageable.class)))
                    .thenReturn(List.of(boundedPhoto));

            PreparedAssessmentContext context = preparationService.prepareAssessment(projectId, "MANUAL");

            assertNotNull(context);
            ProjectAssessmentRequest request = context.request();
            assertNotNull(request);
            assertEquals(1, request.historicalPhotoRecords().size());
            assertEquals("1122334455667788", request.historicalPhotoRecords().get(0).pHash());
            assertEquals("MPLADS-2023-VNS-CAND", request.historicalPhotoRecords().get(0).workCode());

            // Verify Pageable query was called with page 0, size 25 and unpaged was NOT called
            ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(projectPhotoRepository, times(1)).findByPerceptualHashIsNotNullAndProjectIdNot(eq(projectId), pageableCaptor.capture());
            verify(projectPhotoRepository, never()).findByPerceptualHashIsNotNullAndProjectIdNot(projectId);

            Pageable capturedPageable = pageableCaptor.getValue();
            assertNotNull(capturedPageable);
            assertEquals(0, capturedPageable.getPageNumber());
            assertEquals(25, capturedPageable.getPageSize());

            Sort sort = capturedPageable.getSort();
            assertNotNull(sort);
            List<Sort.Order> orders = sort.stream().toList();
            assertEquals(2, orders.size(), "Sort should contain exactly 2 sort orders");
            assertEquals("createdAt", orders.get(0).getProperty());
            assertEquals(Sort.Direction.DESC, orders.get(0).getDirection());
            assertEquals("id", orders.get(1).getProperty());
            assertEquals(Sort.Direction.DESC, orders.get(1).getDirection());
        } finally {
            preparationService.setHistoricalPhotosLimit(0);
        }
    }

    @Test
    @DisplayName("Verify historical photos query uses unpaged repository method when limit is zero")
    void testPrepareAssessment_HistoricalPhotos_ZeroLimitUsesUnpagedQuery() {
        try {
            preparationService.setHistoricalPhotosLimit(0);

            when(projectRepository.findById(projectId)).thenReturn(Optional.of(sampleProject));
            when(measurementBookRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(workOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(projectPhotoRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(projectRepository.findByDistrictAndState("Varanasi", "Uttar Pradesh")).thenReturn(Collections.emptyList());
            when(projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(projectId)).thenReturn(Collections.emptyList());

            PreparedAssessmentContext context = preparationService.prepareAssessment(projectId, "MANUAL");

            assertNotNull(context);
            verify(projectPhotoRepository, times(1)).findByPerceptualHashIsNotNullAndProjectIdNot(projectId);
            verify(projectPhotoRepository, never()).findByPerceptualHashIsNotNullAndProjectIdNot(eq(projectId), any(Pageable.class));
        } finally {
            preparationService.setHistoricalPhotosLimit(0);
        }
    }

    @Test
    @DisplayName("Verify historical photos query uses unpaged repository method when limit is negative")
    void testPrepareAssessment_HistoricalPhotos_NegativeLimitUsesUnpagedQuery() {
        try {
            preparationService.setHistoricalPhotosLimit(-1);

            when(projectRepository.findById(projectId)).thenReturn(Optional.of(sampleProject));
            when(measurementBookRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(workOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(projectPhotoRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
            when(projectRepository.findByDistrictAndState("Varanasi", "Uttar Pradesh")).thenReturn(Collections.emptyList());
            when(projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(projectId)).thenReturn(Collections.emptyList());

            PreparedAssessmentContext context = preparationService.prepareAssessment(projectId, "MANUAL");

            assertNotNull(context);
            verify(projectPhotoRepository, times(1)).findByPerceptualHashIsNotNullAndProjectIdNot(projectId);
            verify(projectPhotoRepository, never()).findByPerceptualHashIsNotNullAndProjectIdNot(eq(projectId), any(Pageable.class));
        } finally {
            preparationService.setHistoricalPhotosLimit(0);
        }
    }

    @Test
    @DisplayName("Verify empty historical photos result is handled safely without error")
    void testPrepareAssessment_HistoricalPhotos_EmptyResultsHandledSafely() {
        when(projectRepository.findById(projectId)).thenReturn(Optional.of(sampleProject));
        when(measurementBookRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(workOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(projectRepository.findByDistrictAndState("Varanasi", "Uttar Pradesh")).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(projectId)).thenReturn(Collections.emptyList());

        PreparedAssessmentContext context = preparationService.prepareAssessment(projectId, "TRIGGER_BILL");

        assertNotNull(context);
        ProjectAssessmentRequest request = context.request();
        assertNotNull(request);
        assertNotNull(request.historicalPhotoRecords());
        assertTrue(request.historicalPhotoRecords().isEmpty());
    }

    @Test
    @DisplayName("Verify multiple historical photo records from different candidate projects are preserved")
    void testPrepareAssessment_HistoricalPhotos_MultipleRecordsPreserved() {
        UUID cand1Id = UUID.randomUUID();
        Project cand1 = new Project();
        cand1.setId(cand1Id);
        cand1.setWorkCode("MPLADS-2022-VNS-001");

        UUID cand2Id = UUID.randomUUID();
        Project cand2 = new Project();
        cand2.setId(cand2Id);
        cand2.setWorkCode("MPLADS-2022-VNS-002");

        ProjectPhoto h1 = new ProjectPhoto();
        h1.setId(UUID.randomUUID());
        h1.setProject(cand1);
        h1.setPerceptualHash("aaaa1111bbbb2222");
        h1.setClaimedConstructionStage("STAGE_1");

        ProjectPhoto h2 = new ProjectPhoto();
        h2.setId(UUID.randomUUID());
        h2.setProject(cand2);
        h2.setPerceptualHash("cccc3333dddd4444");
        h2.setClaimedConstructionStage("STAGE_2");

        when(projectRepository.findById(projectId)).thenReturn(Optional.of(sampleProject));
        when(measurementBookRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(milestoneBillRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(workOrderRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByProjectId(projectId)).thenReturn(Collections.emptyList());
        when(projectRepository.findByDistrictAndState("Varanasi", "Uttar Pradesh")).thenReturn(Collections.emptyList());
        when(projectPhotoRepository.findByPerceptualHashIsNotNullAndProjectIdNot(projectId)).thenReturn(List.of(h1, h2));

        PreparedAssessmentContext context = preparationService.prepareAssessment(projectId, "MANUAL");

        assertNotNull(context);
        ProjectAssessmentRequest request = context.request();
        assertNotNull(request);
        assertEquals(2, request.historicalPhotoRecords().size());
        assertEquals("aaaa1111bbbb2222", request.historicalPhotoRecords().get(0).pHash());
        assertEquals("MPLADS-2022-VNS-001", request.historicalPhotoRecords().get(0).workCode());
        assertEquals("cccc3333dddd4444", request.historicalPhotoRecords().get(1).pHash());
        assertEquals("MPLADS-2022-VNS-002", request.historicalPhotoRecords().get(1).workCode());
    }
}
