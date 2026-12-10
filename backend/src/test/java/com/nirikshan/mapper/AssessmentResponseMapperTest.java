package com.nirikshan.mapper;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nirikshan.client.dto.*;
import com.nirikshan.entity.EngineAssessmentResult;
import com.nirikshan.entity.Project;
import com.nirikshan.entity.ProjectRiskAssessment;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class AssessmentResponseMapperTest {

    private AssessmentResponseMapper mapper;
    private ObjectMapper objectMapper;
    private UUID projectId;
    private Project project;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper().findAndRegisterModules();
        mapper = new AssessmentResponseMapper(objectMapper);
        projectId = UUID.randomUUID();
        project = new Project();
        project.setId(projectId);
        project.setWorkCode("MPLADS-2024-VNS-001");
        project.setTitle("Baragaon Road");
    }

    @Test
    @DisplayName("Verify null assessment entity returns null")
    void testToResponse_NullEntity() {
        assertNull(mapper.toResponse(null));
        assertNull(mapper.toResponse(null, projectId));
    }

    @Test
    @DisplayName("Verify full assessment mapping with all 5 engine results, triangulation, and explainability")
    void testToResponse_FullMapping() throws Exception {
        UUID assessmentId = UUID.randomUUID();
        OffsetDateTime now = OffsetDateTime.now();

        ProjectRiskAssessment pra = new ProjectRiskAssessment();
        pra.setId(assessmentId);
        pra.setProject(project);
        pra.setAssessmentTimestamp(now);
        pra.setModelVersion("v1.2.0");
        pra.setVerificationPriorityScore(new BigDecimal("78.50"));
        pra.setPriorityLevel("HIGH");
        pra.setDataCompletenessIndex(new BigDecimal("0.925"));
        pra.setCompletenessStatus("COMPLETE_EVALUATION");

        // Primary risk factors JSON with drivers and crossEvidenceTriangulation
        Map<String, Object> primaryFactors = new LinkedHashMap<>();
        primaryFactors.put("drivers", List.of(
                new PrimaryRiskDriver("Cost Anomaly", "+25.0 pts", "Rate exceeds peer average", List.of("item-1"), Collections.emptyList(), Collections.emptyList())
        ));
        Map<String, Object> triMap = new LinkedHashMap<>();
        triMap.put("isMbExpenditureSynchronized", true);
        triMap.put("isVisualStageConsistent", false);
        triMap.put("isGeotagWithinTolerance", true);
        triMap.put("duplicateSpatialFound", false);
        triMap.put("costDelayPlausible", true);
        triMap.put("progressPhotoConsistent", false);
        triMap.put("duplicateBoundarySuspicious", false);
        triMap.put("contractorOvercommitted", null);
        primaryFactors.put("crossEvidenceTriangulation", triMap);
        pra.setPrimaryRiskFactors(objectMapper.writeValueAsString(primaryFactors));

        // Suggested field checkpoints JSON
        pra.setSuggestedFieldCheckpoints(objectMapper.writeValueAsString(List.of(
                new SuggestedFieldCheckpoint("Inspect road layer thickness", null)
        )));

        // 5 Engine Results
        // 1. Cost Anomaly
        EngineAssessmentResult cost = new EngineAssessmentResult();
        cost.setId(UUID.randomUUID());
        cost.setEngineName("COST_ANOMALY");
        cost.setStatus("EVALUATED");
        cost.setScore(new BigDecimal("45.25"));
        cost.setConfidence(new BigDecimal("0.850"));
        cost.setLimitations(null);
        Map<String, Object> costMeta = Map.of("explanation", "Unit cost outlier detected", "comparisonBasis", "SCHEDULE_OF_RATES");
        cost.setEngineMetadata(objectMapper.writeValueAsString(costMeta));
        pra.addEngineResult(cost);

        // 2. Duplicate Detection
        EngineAssessmentResult dup = new EngineAssessmentResult();
        dup.setId(UUID.randomUUID());
        dup.setEngineName("DUPLICATE_DETECTION");
        dup.setStatus("EVALUATED");
        dup.setScore(new BigDecimal("82.00"));
        dup.setConfidence(new BigDecimal("0.900"));
        dup.setLimitations("Limited nearby road spatial coordinates");
        Map<String, Object> dupMeta = Map.of("screenedCandidatesCount", 5, "highestRiskScore", 82.0, "closestDistanceMeters", 45.2);
        dup.setEngineMetadata(objectMapper.writeValueAsString(dupMeta));
        pra.addEngineResult(dup);

        // 3. Delay Prediction
        EngineAssessmentResult delay = new EngineAssessmentResult();
        delay.setId(UUID.randomUUID());
        delay.setEngineName("DELAY_PREDICTION");
        delay.setStatus("INSUFFICIENT_DATA");
        delay.setScore(null); // null score must remain null!
        delay.setConfidence(new BigDecimal("0.300"));
        delay.setLimitations("Missing milestone 2 date");
        delay.setEngineMetadata(objectMapper.writeValueAsString(Map.of("explanation", "Milestone timeline incomplete")));
        pra.addEngineResult(delay);

        // 4. Progress Expenditure
        EngineAssessmentResult prog = new EngineAssessmentResult();
        prog.setId(UUID.randomUUID());
        prog.setEngineName("PROGRESS_EXPENDITURE");
        prog.setStatus("EVALUATED");
        prog.setScore(new BigDecimal("30.00"));
        prog.setConfidence(new BigDecimal("0.880"));
        prog.setLimitations(null);
        prog.setEngineMetadata(objectMapper.writeValueAsString(Map.of("divergenceIndex", 0.15)));
        pra.addEngineResult(prog);

        // 5. Visual Evidence
        EngineAssessmentResult vis = new EngineAssessmentResult();
        vis.setId(UUID.randomUUID());
        vis.setEngineName("VISUAL_EVIDENCE");
        vis.setStatus("FAILED");
        vis.setScore(null);
        vis.setConfidence(null);
        vis.setLimitations("Photo corrupted or inaccessible");
        vis.setEngineMetadata(objectMapper.writeValueAsString(Map.of("explanation", "Photo EXIF could not be parsed")));
        pra.addEngineResult(vis);

        HistoricalAssessmentResponse response = mapper.toResponse(pra);

        assertNotNull(response);
        assertEquals(assessmentId, response.id());
        assertEquals(assessmentId, response.assessmentId());
        assertEquals(projectId, response.projectId());
        assertEquals(now, response.assessmentTimestamp());
        assertEquals("v1.2.0", response.modelVersion());
        assertEquals(78.50, response.verificationPriorityScore());
        assertEquals("HIGH", response.priorityLevel());
        assertEquals(0.925, response.dataCompletenessIndex());
        assertEquals("COMPLETE_EVALUATION", response.completenessStatus());

        // Assessment Summary
        assertNotNull(response.assessmentSummary());
        assertEquals(projectId, response.assessmentSummary().projectId());
        assertEquals(78.50, response.assessmentSummary().verificationPriorityScore());
        assertEquals("HIGH", response.assessmentSummary().priorityLevel());
        assertEquals(0.925, response.assessmentSummary().dataCompletenessIndex());
        assertEquals(now, response.assessmentSummary().evaluatedAt());

        // Cross Evidence Triangulation
        assertNotNull(response.crossEvidenceTriangulation());
        assertTrue(response.crossEvidenceTriangulation().isMbExpenditureSynchronized());
        assertFalse(response.crossEvidenceTriangulation().isVisualStageConsistent());
        assertTrue(response.crossEvidenceTriangulation().isGeotagWithinTolerance());
        assertFalse(response.crossEvidenceTriangulation().duplicateSpatialFound());
        assertTrue(response.crossEvidenceTriangulation().costDelayPlausible());
        assertFalse(response.crossEvidenceTriangulation().progressPhotoConsistent());
        assertFalse(response.crossEvidenceTriangulation().duplicateBoundarySuspicious());
        assertNull(response.crossEvidenceTriangulation().contractorOvercommitted());

        // Explainability
        assertNotNull(response.explainability());
        assertEquals(1, response.explainability().primaryRiskDrivers().size());
        assertEquals("Cost Anomaly", response.explainability().primaryRiskDrivers().get(0).factor());
        assertEquals(1, response.explainability().suggestedFieldCheckpoints().size());
        assertEquals("Inspect road layer thickness", response.explainability().suggestedFieldCheckpoints().get(0).checkpoint());

        // Five Engine Results
        assertNotNull(response.engineResults());

        // Cost
        assertNotNull(response.engineResults().costAnomaly());
        assertEquals("EVALUATED", response.engineResults().costAnomaly().status());
        assertEquals(45.25, response.engineResults().costAnomaly().score());
        assertEquals(0.850, response.engineResults().costAnomaly().confidence());
        assertEquals("Unit cost outlier detected", response.engineResults().costAnomaly().explanation());

        // Duplicate
        assertNotNull(response.engineResults().duplicateRisk());
        assertEquals("EVALUATED", response.engineResults().duplicateRisk().status());
        assertEquals(82.00, response.engineResults().duplicateRisk().score());
        assertEquals(0.900, response.engineResults().duplicateRisk().confidence());
        assertEquals("Limited nearby road spatial coordinates", response.engineResults().duplicateRisk().limitations());
        assertEquals(5, response.engineResults().duplicateRisk().screenedCandidatesCount());

        // Delay (null score preserved!)
        assertNotNull(response.engineResults().delayRisk());
        assertEquals("INSUFFICIENT_DATA", response.engineResults().delayRisk().status());
        assertNull(response.engineResults().delayRisk().score());
        assertEquals(0.300, response.engineResults().delayRisk().confidence());
        assertEquals("Missing milestone 2 date", response.engineResults().delayRisk().limitations());

        // Progress Spend
        assertNotNull(response.engineResults().progressSpendDivergence());
        assertEquals("EVALUATED", response.engineResults().progressSpendDivergence().status());
        assertEquals(30.00, response.engineResults().progressSpendDivergence().score());
        assertEquals(0.880, response.engineResults().progressSpendDivergence().confidence());
        assertEquals(0.15, response.engineResults().progressSpendDivergence().divergenceIndex());

        // Visual Evidence (failed status and null score preserved!)
        assertNotNull(response.engineResults().visualEvidence());
        assertEquals("FAILED", response.engineResults().visualEvidence().status());
        assertNull(response.engineResults().visualEvidence().score());
        assertNull(response.engineResults().visualEvidence().confidence());
        assertEquals("Photo corrupted or inaccessible", response.engineResults().visualEvidence().limitations());
    }

    @Test
    @DisplayName("Verify fallback projectId is used when project relation is null")
    void testToResponse_FallbackProjectId() {
        ProjectRiskAssessment pra = new ProjectRiskAssessment();
        pra.setId(UUID.randomUUID());
        pra.setProject(null);
        pra.setPriorityLevel("LOW");
        pra.setCompletenessStatus("PARTIAL");

        HistoricalAssessmentResponse response = mapper.toResponse(pra, projectId);

        assertNotNull(response);
        assertEquals(projectId, response.projectId());
        assertEquals(projectId, response.assessmentSummary().projectId());
    }

    @Test
    @DisplayName("Verify descriptive AI service engine names map correctly to canonical engine slots")
    void testToResponse_DescriptiveEngineNames() throws Exception {
        ProjectRiskAssessment pra = new ProjectRiskAssessment();
        pra.setId(UUID.randomUUID());
        pra.setProject(project);

        EngineAssessmentResult cost = new EngineAssessmentResult();
        cost.setEngineName("Item Rate Outlier Detection Engine");
        cost.setStatus("EVALUATED");
        cost.setScore(new BigDecimal("40.00"));
        pra.addEngineResult(cost);

        EngineAssessmentResult dup = new EngineAssessmentResult();
        dup.setEngineName("Cross-Scheme Spatial-Temporal Duplicate Detection Engine");
        dup.setStatus("EVALUATED");
        dup.setScore(new BigDecimal("70.00"));
        pra.addEngineResult(dup);

        EngineAssessmentResult delay = new EngineAssessmentResult();
        delay.setEngineName("Physical Progress-Delay Forecasting Engine");
        delay.setStatus("EVALUATED");
        delay.setScore(new BigDecimal("50.00"));
        pra.addEngineResult(delay);

        EngineAssessmentResult prog = new EngineAssessmentResult();
        prog.setEngineName("Progress-Expenditure Consistency Engine");
        prog.setStatus("EVALUATED");
        prog.setScore(new BigDecimal("20.00"));
        pra.addEngineResult(prog);

        EngineAssessmentResult vis = new EngineAssessmentResult();
        vis.setEngineName("Visual Evidence Engine");
        vis.setStatus("EVALUATED");
        vis.setScore(new BigDecimal("60.00"));
        pra.addEngineResult(vis);

        HistoricalAssessmentResponse response = mapper.toResponse(pra);

        assertNotNull(response.engineResults().costAnomaly());
        assertNotNull(response.engineResults().duplicateRisk());
        assertNotNull(response.engineResults().delayRisk());
        assertNotNull(response.engineResults().progressSpendDivergence());
        assertNotNull(response.engineResults().visualEvidence());
    }

    @Test
    @DisplayName("Verify screenedCandidatesCount genuine zero remains zero (not null)")
    void testDuplicateEngine_ScreenedCandidatesCount_GenuineZeroRemainsZero() throws Exception {
        ProjectRiskAssessment pra = new ProjectRiskAssessment();
        pra.setId(UUID.randomUUID());
        pra.setProject(project);

        EngineAssessmentResult dup = new EngineAssessmentResult();
        dup.setEngineName("DUPLICATE_DETECTION");
        dup.setStatus("EVALUATED");
        dup.setScore(new BigDecimal("10.00"));
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("screenedCandidatesCount", 0);
        dup.setEngineMetadata(objectMapper.writeValueAsString(meta));
        pra.addEngineResult(dup);

        HistoricalAssessmentResponse response = mapper.toResponse(pra);

        assertNotNull(response.engineResults().duplicateRisk());
        assertEquals(Integer.valueOf(0), response.engineResults().duplicateRisk().screenedCandidatesCount());
    }

    @Test
    @DisplayName("Verify screenedCandidatesCount genuine positive value is preserved")
    void testDuplicateEngine_ScreenedCandidatesCount_GenuinePositiveRemainsPositive() throws Exception {
        ProjectRiskAssessment pra = new ProjectRiskAssessment();
        pra.setId(UUID.randomUUID());
        pra.setProject(project);

        EngineAssessmentResult dup = new EngineAssessmentResult();
        dup.setEngineName("DUPLICATE_DETECTION");
        dup.setStatus("EVALUATED");
        dup.setScore(new BigDecimal("65.00"));
        Map<String, Object> meta = new LinkedHashMap<>();
        meta.put("screenedCandidatesCount", 5);
        dup.setEngineMetadata(objectMapper.writeValueAsString(meta));
        pra.addEngineResult(dup);

        HistoricalAssessmentResponse response = mapper.toResponse(pra);

        assertNotNull(response.engineResults().duplicateRisk());
        assertEquals(Integer.valueOf(5), response.engineResults().duplicateRisk().screenedCandidatesCount());
    }

    @Test
    @DisplayName("Verify screenedCandidatesCount missing or null remains null (not coerced to zero)")
    void testDuplicateEngine_ScreenedCandidatesCount_MissingOrNullRemainsNull() throws Exception {
        ProjectRiskAssessment pra = new ProjectRiskAssessment();
        pra.setId(UUID.randomUUID());
        pra.setProject(project);

        // Subcase A: metadata has explicit null
        EngineAssessmentResult dupNull = new EngineAssessmentResult();
        dupNull.setEngineName("DUPLICATE_DETECTION");
        dupNull.setStatus("INSUFFICIENT_DATA");
        Map<String, Object> metaNull = new LinkedHashMap<>();
        metaNull.put("screenedCandidatesCount", null);
        dupNull.setEngineMetadata(objectMapper.writeValueAsString(metaNull));
        pra.addEngineResult(dupNull);

        HistoricalAssessmentResponse responseNull = mapper.toResponse(pra);
        assertNotNull(responseNull.engineResults().duplicateRisk());
        assertNull(responseNull.engineResults().duplicateRisk().screenedCandidatesCount());

        // Subcase B: metadata completely lacks screenedCandidatesCount key
        ProjectRiskAssessment praMissing = new ProjectRiskAssessment();
        praMissing.setId(UUID.randomUUID());
        praMissing.setProject(project);

        EngineAssessmentResult dupMissing = new EngineAssessmentResult();
        dupMissing.setEngineName("DUPLICATE_DETECTION");
        dupMissing.setStatus("INSUFFICIENT_DATA");
        dupMissing.setEngineMetadata(objectMapper.writeValueAsString(Map.of("explanation", "No candidates queried")));
        praMissing.addEngineResult(dupMissing);

        HistoricalAssessmentResponse responseMissing = mapper.toResponse(praMissing);
        assertNotNull(responseMissing.engineResults().duplicateRisk());
        assertNull(responseMissing.engineResults().duplicateRisk().screenedCandidatesCount());
    }

    @Test
    @DisplayName("Verify historical disclaimer is presentation-level audit notice")
    void testHistoricalDisclaimer_PreservesApplicationNotice() {
        ProjectRiskAssessment pra = new ProjectRiskAssessment();
        pra.setId(UUID.randomUUID());
        pra.setProject(project);
        pra.setVerificationPriorityScore(new BigDecimal("50.00"));

        HistoricalAssessmentResponse response = mapper.toResponse(pra);

        assertNotNull(response.assessmentSummary());
        assertEquals("Historical persisted assessment record.", response.assessmentSummary().disclaimer());
    }
}
