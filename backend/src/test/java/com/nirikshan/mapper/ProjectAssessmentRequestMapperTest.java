package com.nirikshan.mapper;

import com.nirikshan.client.dto.*;
import com.nirikshan.entity.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProjectAssessmentRequestMapperTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    private ProjectAssessmentRequestMapper mapper;

    @BeforeEach
    void setUp() {
        mapper = new ProjectAssessmentRequestMapper();
    }

    private Project createSampleProject(UUID projectId, String workCode, boolean withGeometry) {
        Project p = new Project();
        p.setId(projectId);
        p.setWorkCode(workCode);
        p.setTitle("Construction of CC Road in Baragaon");
        p.setDescription("500m concrete road");
        p.setWorkCategory("ROADS");
        p.setDistrict("Varanasi");
        p.setState("Uttar Pradesh");
        p.setSanctionedAmount(new BigDecimal("1500000.00"));
        p.setCumulativeExpenditure(new BigDecimal("1200000.00"));
        p.setReportedPhysicalProgressPct(new BigDecimal("80.00"));
        p.setSanctionDate(LocalDate.of(2023, 1, 15));
        p.setWorkOrderDate(LocalDate.of(2023, 2, 20));
        p.setStipulatedCompletionDate(LocalDate.of(2023, 8, 20));

        if (withGeometry) {
            Point pt = GEOMETRY_FACTORY.createPoint(new Coordinate(82.8122, 25.4851)); // X=long, Y=lat
            p.setLocationGeom(pt);
            p.setLocationPrecision("EXACT_GPS");
        }
        return p;
    }

    // -------------------------------------------------------------------------
    // 1. Full Mapping Success
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify complete domain aggregate mapping produces valid ProjectAssessmentRequest")
    void testFullDomainMappingSuccess() {
        UUID projectId = UUID.randomUUID();
        Project project = createSampleProject(projectId, "MPLADS-2024-VNS-001", true);

        // MB and Entries
        MeasurementBook mb = new MeasurementBook();
        mb.setId(UUID.randomUUID());
        mb.setProject(project);
        mb.setMbNumber("MB-VNS-2024-001");

        MbEntry entry = new MbEntry();
        entry.setId(UUID.randomUUID());
        entry.setMeasurementBook(mb);
        entry.setItemCode("PWD-ROAD-CC-04");
        entry.setNormalizedItemDescription("Cement Concrete M20 Pavement");
        entry.setSpecificationGrade("M20_CONCRETE");
        entry.setSorEditionYear(2022);
        entry.setTotalQuantity(new BigDecimal("320.500"));
        entry.setUnitOfMeasure("cum");
        entry.setClaimedRate(new BigDecimal("5800.00"));
        entry.setRegion("Varanasi_Plain");

        // Bills
        MilestoneBill bill = new MilestoneBill();
        bill.setId(UUID.randomUUID());
        bill.setProject(project);
        bill.setBillNumber("RB-01");
        bill.setClaimedAmount(new BigDecimal("450000.00"));
        bill.setClaimedMilestonePct(new BigDecimal("80.00"));
        bill.setSubmissionDate(LocalDate.of(2024, 2, 10));

        // Contractor and Observations
        ContractorRecord contractor = new ContractorRecord();
        contractor.setId(UUID.randomUUID());
        contractor.setReportedName("M/s Purvanchal Infra");

        WorkOrder wo = new WorkOrder();
        wo.setId(UUID.randomUUID());
        wo.setProject(project);
        wo.setContractor(contractor);
        wo.setWorkOrderNumber("WO-2023-089");

        ContractorPerformanceObservation obs = new ContractorPerformanceObservation();
        obs.setId(UUID.randomUUID());
        obs.setContractor(contractor);
        obs.setProject(project);
        obs.setObservationType("DELAY_WARNING");
        obs.setReportedDelayDays(new BigDecimal("15.00"));

        // Photo Evidence
        EvidenceRecord evPhoto = new EvidenceRecord();
        evPhoto.setId(UUID.randomUUID());
        evPhoto.setSourceReferenceId("ev-photo-001");

        ProjectPhoto photo = new ProjectPhoto();
        photo.setId(UUID.randomUUID());
        photo.setProject(project);
        photo.setEvidenceRecord(evPhoto);
        photo.setClaimedConstructionStage("SURFACE_PAVING");
        photo.setPerceptualHash("a1b2c3d4e5f60718");
        photo.setExifLatitude(25.4851);
        photo.setExifLongitude(82.8122);
        photo.setExifCaptureTimestamp(OffsetDateTime.now());
        photo.setCameraModelSanitized("Samsung SM-G991B");

        // Historical Photo (from another project)
        Project otherProject = createSampleProject(UUID.randomUUID(), "MPLADS-2022-VNS-0118", true);
        EvidenceRecord evHist = new EvidenceRecord();
        evHist.setId(UUID.randomUUID());
        evHist.setSourceReferenceId("hist-ev-001");

        ProjectPhoto histPhoto = new ProjectPhoto();
        histPhoto.setId(UUID.randomUUID());
        histPhoto.setProject(otherProject);
        histPhoto.setEvidenceRecord(evHist);
        histPhoto.setClaimedConstructionStage("SURFACE_PAVING");
        histPhoto.setPerceptualHash("f8e7d6c5b4a30219");
        histPhoto.setExifCaptureTimestamp(OffsetDateTime.now().minusYears(1));

        // Candidate Project
        Project candidate = createSampleProject(UUID.randomUUID(), "MPLADS-2022-VNS-0118", true);

        ProjectAssessmentRequest request = mapper.mapToRequest(
                project,
                List.of(mb),
                List.of(entry),
                List.of(bill),
                wo,
                contractor,
                List.of(obs),
                List.of(photo),
                List.of(histPhoto),
                List.of(candidate),
                "RUNNING_BILL_SUBMISSION"
        );

        assertNotNull(request);

        // Verify Context
        assertEquals(projectId, request.assessmentContext().projectId());
        assertEquals("MPLADS-2024-VNS-001", request.assessmentContext().workCode());
        assertEquals("RUNNING_BILL_SUBMISSION", request.assessmentContext().triggerType());

        // Verify Master & Coordinates
        assertEquals("Construction of CC Road in Baragaon", request.projectMaster().title());
        assertNotNull(request.projectMaster().coordinates());
        assertEquals(25.4851, request.projectMaster().coordinates().latitude());
        assertEquals(82.8122, request.projectMaster().coordinates().longitude());

        // Verify Financials
        assertEquals(1500000.0, request.financials().sanctionedAmount());
        assertEquals(1200000.0, request.financials().cumulativeExpenditure());
        assertEquals(450000.0, request.financials().latestBillClaimedAmount());
        assertEquals(80.0, request.financials().claimedMilestonePct());

        // Verify Cost Analysis Items
        assertEquals(1, request.costAnalysisItems().size());
        assertEquals("PWD-ROAD-CC-04", request.costAnalysisItems().get(0).sorItemCode());
        assertEquals(320.5, request.costAnalysisItems().get(0).quantity());
        assertEquals(5800.0, request.costAnalysisItems().get(0).claimedRate());

        // Verify Duplicate Candidates
        assertEquals(1, request.duplicateCandidateProjects().size());
        assertEquals("MPLADS-2022-VNS-0118", request.duplicateCandidateProjects().get(0).workCode());

        // Verify Timeline
        assertNotNull(request.timeline());
        assertEquals(LocalDate.of(2023, 1, 15), request.timeline().sanctionDate());

        // Verify Contractor
        assertNotNull(request.reportedContractorRecord());
        assertEquals("M/s Purvanchal Infra", request.reportedContractorRecord().contractorName());
        assertEquals(1.0, request.reportedContractorRecord().pastDelayFrequencyRatio());
        assertEquals(15.0, request.reportedContractorRecord().averageDelayDays());

        // Verify Photo Evidence
        assertEquals(1, request.photoEvidence().size());
        assertEquals("ev-photo-001", request.photoEvidence().get(0).evidenceRef());
        assertEquals("SURFACE_PAVING", request.photoEvidence().get(0).claimedStage());
        assertEquals("a1b2c3d4e5f60718", request.photoEvidence().get(0).pHash());
        assertNotNull(request.photoEvidence().get(0).exif());

        // Verify Historical Photo
        assertEquals(1, request.historicalPhotoRecords().size());
        assertEquals("hist-ev-001", request.historicalPhotoRecords().get(0).evidenceRef());
        assertEquals("f8e7d6c5b4a30219", request.historicalPhotoRecords().get(0).pHash());
    }

    // -------------------------------------------------------------------------
    // 2. Missing Coordinates (null locationGeom)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify missing locationGeom maps coordinates to null without failure")
    void testMissingCoordinatesMapping() {
        UUID projectId = UUID.randomUUID();
        Project project = createSampleProject(projectId, "MPLADS-2024-VNS-NO-GEOM", false);

        ProjectAssessmentRequest request = mapper.mapToRequest(
                project,
                null, null, null, null, null, null, null, null, null, null
        );

        assertNotNull(request);
        assertNull(request.projectMaster().coordinates(), "Coordinates must be null when locationGeom is absent");
        assertEquals("MANUAL_ASSESSMENT", request.assessmentContext().triggerType());
    }

    // -------------------------------------------------------------------------
    // 3. Missing Financial Bills (fallback to master physical progress)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify fallback to master reported progress when bills list is empty")
    void testMissingBillsFallbackToMasterProgress() {
        UUID projectId = UUID.randomUUID();
        Project project = createSampleProject(projectId, "MPLADS-2024-VNS-NO-BILLS", true);

        ProjectAssessmentRequest request = mapper.mapToRequest(
                project,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                null, null, null,
                Collections.emptyList(),
                Collections.emptyList(),
                Collections.emptyList(),
                "SWEEP"
        );

        assertNotNull(request);
        assertNull(request.financials().latestBillClaimedAmount(), "latestBillClaimedAmount must be null");
        assertEquals(80.0, request.financials().claimedMilestonePct(), "Should fall back to master progress pct");
    }

    // -------------------------------------------------------------------------
    // 4. Candidate Project Self-Exclusion
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify candidate project list excludes the project being assessed")
    void testCandidateSelfExclusion() {
        UUID projectId = UUID.randomUUID();
        Project project = createSampleProject(projectId, "MPLADS-2024-VNS-SELF", true);
        Project sameProjectInCandidateList = createSampleProject(projectId, "MPLADS-2024-VNS-SELF", true);
        Project realCandidate = createSampleProject(UUID.randomUUID(), "MPLADS-2022-VNS-DIFF", true);

        ProjectAssessmentRequest request = mapper.mapToRequest(
                project,
                null, null, null, null, null, null, null, null,
                List.of(sameProjectInCandidateList, realCandidate),
                null
        );

        assertNotNull(request);
        assertEquals(1, request.duplicateCandidateProjects().size(), "Candidate list must filter out self");
        assertEquals("MPLADS-2022-VNS-DIFF", request.duplicateCandidateProjects().get(0).workCode());
    }

    // -------------------------------------------------------------------------
    // 5. Historical Photo Filtering & Self Exclusion
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify historical photo mapping excludes null/blank pHash and current project")
    void testHistoricalPhotoFiltering() {
        UUID projectId = UUID.randomUUID();
        Project currentProject = createSampleProject(projectId, "MPLADS-2024-VNS-MAIN", true);

        UUID otherProjectId = UUID.randomUUID();
        Project otherProject = createSampleProject(otherProjectId, "MPLADS-2022-VNS-OTHER", true);

        // 1. Photo from same project (must be excluded)
        ProjectPhoto selfPhoto = new ProjectPhoto();
        selfPhoto.setId(UUID.randomUUID());
        selfPhoto.setProject(currentProject);
        selfPhoto.setPerceptualHash("1111222233334444");

        // 2. Photo with null perceptual hash (must be excluded)
        ProjectPhoto nullHashPhoto = new ProjectPhoto();
        nullHashPhoto.setId(UUID.randomUUID());
        nullHashPhoto.setProject(otherProject);
        nullHashPhoto.setPerceptualHash(null);

        // 3. Photo with blank perceptual hash (must be excluded)
        ProjectPhoto blankHashPhoto = new ProjectPhoto();
        blankHashPhoto.setId(UUID.randomUUID());
        blankHashPhoto.setProject(otherProject);
        blankHashPhoto.setPerceptualHash("   ");

        // 4. Valid historical photo from other project
        ProjectPhoto validPhoto = new ProjectPhoto();
        UUID validPhotoId = UUID.randomUUID();
        validPhoto.setId(validPhotoId);
        validPhoto.setProject(otherProject);
        validPhoto.setPerceptualHash("aaaabbbbccccdddd");
        validPhoto.setClaimedConstructionStage("FOUNDATION");

        ProjectAssessmentRequest request = mapper.mapToRequest(
                currentProject,
                null, null, null, null, null, null, null,
                List.of(selfPhoto, nullHashPhoto, blankHashPhoto, validPhoto),
                null,
                "MANUAL_ASSESSMENT"
        );

        assertNotNull(request);
        assertEquals(1, request.historicalPhotoRecords().size(), "Only the valid historical photo should be mapped");
        HistoricalPhotoRecordInput mapped = request.historicalPhotoRecords().get(0);
        assertEquals("aaaabbbbccccdddd", mapped.pHash());
        assertEquals(otherProjectId.toString(), mapped.projectId());
        assertEquals("MPLADS-2022-VNS-OTHER", mapped.workCode());
        assertEquals("FOUNDATION", mapped.claimedStage());
        assertEquals("hist-photo-" + validPhotoId, mapped.evidenceRef());
    }

    // -------------------------------------------------------------------------
    // 6. Null Project Throws IllegalArgumentException
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify null project throws IllegalArgumentException")
    void testNullProjectThrowsException() {
        assertThrows(IllegalArgumentException.class, () ->
                mapper.mapToRequest(null, null, null, null, null, null, null, null, null, null, null)
        );
    }
}
