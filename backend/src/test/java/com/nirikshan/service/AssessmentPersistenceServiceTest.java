package com.nirikshan.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nirikshan.client.dto.*;
import com.nirikshan.entity.EngineAssessmentResult;
import com.nirikshan.entity.Project;
import com.nirikshan.entity.ProjectRiskAssessment;
import com.nirikshan.repository.ProjectRiskAssessmentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AssessmentPersistenceServiceTest {

    @Mock
    private ProjectRiskAssessmentRepository assessmentRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @InjectMocks
    private AssessmentPersistenceService persistenceService;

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
    }

    private ProjectAssessmentResponse createFullFiveEngineResponse(UUID projId, Double score, String level, Double dci) {
        AssessmentSummary summary = new AssessmentSummary(
                projId,
                score,
                level,
                dci,
                "COMPLETE_EVALUATION",
                OffsetDateTime.now(),
                "1.0.0-synthetic-baseline",
                "Illustrative synthetic assessment."
        );

        CostAnomalyEngineResult cost = new CostAnomalyEngineResult(
                "EVALUATED", 45.0, 0.85, "High confidence on unit cost data", null,
                List.of("ev-mb-item-1"), Collections.emptyList(), Collections.emptyList(),
                "Item Rate Outlier Detection Engine", "UNIT_RATE_OUTLIER", "Cement concrete rate exceeds peer range",
                Map.of("deviationPct", 23.5, "unitRate", 4850.0), "DISTRICT_SCHEDULE_OF_RATES", "Verify contractor rate analysis",
                Collections.emptyList()
        );

        DuplicateDetectionEngineResult dup = new DuplicateDetectionEngineResult(
                "EVALUATED", 82.5, 0.90, "High confidence across spatial & semantic overlap", null,
                Collections.emptyList(), List.of("cand-proj-2"), Collections.emptyList(),
                "Cross-Scheme Spatial-Temporal Duplicate Detection Engine", "HIGH_OVERLAP_SUSPECTED", "Potential double billing with state road project",
                3, 82.5, 34.2,
                Map.of("spatialProximityMeters", 34.2, "titleSimilarity", 0.91), "SPATIAL_AND_TITLE_OVERLAP", "Conduct ground physical inspection of road boundaries",
                Collections.emptyList()
        );

        DelayPredictionEngineResult delay = new DelayPredictionEngineResult(
                "EVALUATED", 60.0, 0.80, "Sufficient historical progress markers", null,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                "Physical Progress-Delay Forecasting Engine", "DELAY_PROJECTED", "Project milestones lagging scheduled dates",
                Map.of("daysDelayed", 45, "burnRate", 0.72), "MILESTONE_TIMELINE_COMPARISON", "Check implementing agency site report",
                Collections.emptyList()
        );

        ProgressExpenditureEngineResult progress = new ProgressExpenditureEngineResult(
                "EVALUATED", 30.0, 0.85, "Financials and progress records align closely", null,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                "Progress-Expenditure Consistency Engine", "PROGRESS_SPEND_ALIGNED", "Expenditure matches reported physical progress",
                0.0,
                Map.of("expenditurePct", 80.0, "physicalProgressPct", 80.0), "BILL_TO_MB_COMPARISON", "Routine verification",
                Collections.emptyList()
        );

        VisualEvidenceEngineResult visual = new VisualEvidenceEngineResult(
                "EVALUATED", 15.0, 0.70, "Timestamp metadata matches inspection logs", null,
                List.of("ev-photo-1"), Collections.emptyList(), Collections.emptyList(),
                "Photo Metadata & Reported-Stage Consistency Engine", "STAGE_PROGRESS_ALIGNED", "Photo EXIF metadata consistent with stage",
                0.0, 0.0, 0.0, 0.0, Map.of("exifValid", true), "SITE_PHOTO_INSPECTION", "Verify geo-tags on site",
                Collections.emptyList()
        );

        EngineResultsCollection collection = new EngineResultsCollection(cost, dup, delay, progress, visual);
        CrossEvidenceTriangulation tri = new CrossEvidenceTriangulation(true, true, true, true, null);
        ExplainabilityReport exp = new ExplainabilityReport(
                List.of(new PrimaryRiskDriver("Duplicate Scope", "+18.3 pts", "High overlap with adjacent scheme", Collections.emptyList(), Collections.emptyList(), Collections.emptyList())),
                List.of(new SuggestedFieldCheckpoint("Execute physical boundary check on Baragaon road", null))
        );

        return new ProjectAssessmentResponse(summary, collection, tri, exp);
    }

    // -------------------------------------------------------------------------
    // 1. Successful Persistence of Full 5-Engine Assessment & Triangulation
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify successful atomic persistence of parent assessment, 5 child engine results and triangulation flags")
    void testPersistAssessment_SuccessfulFiveEngines() {
        ProjectAssessmentResponse response = createFullFiveEngineResponse(projectId, 54.25, "HIGH", 0.950);

        when(assessmentRepository.save(any(ProjectRiskAssessment.class)))
                .thenAnswer(inv -> {
                    ProjectRiskAssessment pra = inv.getArgument(0);
                    if (pra.getId() == null) {
                        pra.setId(UUID.randomUUID());
                    }
                    return pra;
                });

        ProjectRiskAssessment saved = persistenceService.persistAssessment(sampleProject, response);

        assertNotNull(saved);
        assertNotNull(saved.getId());
        assertEquals(sampleProject, saved.getProject());
        assertEquals(new BigDecimal("54.25"), saved.getVerificationPriorityScore());
        assertEquals("HIGH", saved.getPriorityLevel());
        assertEquals(new BigDecimal("0.950"), saved.getDataCompletenessIndex());
        assertEquals("COMPLETE_EVALUATION", saved.getCompletenessStatus());
        assertEquals("1.0.0-synthetic-baseline", saved.getModelVersion());

        // Verify JSON fields: Risk drivers separate from triangulation flags
        assertNotNull(saved.getPrimaryRiskFactors());
        assertTrue(saved.getPrimaryRiskFactors().contains("Duplicate Scope"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"costDelayPlausible\":null"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"progressPhotoConsistent\":null"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"duplicateBoundarySuspicious\":null"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"contractorOvercommitted\":null"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"isMbExpenditureSynchronized\":true"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"isVisualStageConsistent\":true"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"isGeotagWithinTolerance\":true"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"duplicateSpatialFound\":true"));

        assertNotNull(saved.getSuggestedFieldCheckpoints());
        assertTrue(saved.getSuggestedFieldCheckpoints().contains("Execute physical boundary check"));

        // Verify all 5 child engine results were attached with bidirectional references
        List<EngineAssessmentResult> engineResults = saved.getEngineResults();
        assertEquals(5, engineResults.size());

        for (EngineAssessmentResult ear : engineResults) {
            assertSame(saved, ear.getRiskAssessment());
            assertNotNull(ear.getEngineName());
            assertEquals("EVALUATED", ear.getStatus());
            assertNotNull(ear.getScore());
            assertNotNull(ear.getConfidence());
            assertNotNull(ear.getEngineMetadata());
            assertTrue(ear.getEngineMetadata().contains("observedValues"));
        }

        // Verify repository interaction
        ArgumentCaptor<ProjectRiskAssessment> captor = ArgumentCaptor.forClass(ProjectRiskAssessment.class);
        verify(assessmentRepository).save(captor.capture());
        ProjectRiskAssessment captured = captor.getValue();
        assertEquals(5, captured.getEngineResults().size());
    }

    // -------------------------------------------------------------------------
    // 2. Null VPS and Insufficient Data Gracefully Handled
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify persistence when VPS is null and an engine reports INSUFFICIENT_DATA")
    void testPersistAssessment_NullVpsAndInsufficientData() {
        AssessmentSummary summary = new AssessmentSummary(
                projectId,
                null, // Null VPS
                "UNKNOWN",
                0.200,
                "INSUFFICIENT_DATA",
                OffsetDateTime.now(),
                "1.0.0-synthetic-baseline",
                "Insufficient evidence for priority score."
        );

        CostAnomalyEngineResult cost = new CostAnomalyEngineResult(
                "INSUFFICIENT_DATA", null, null, null, "No item rates recorded in measurement books",
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                "Item Rate Outlier Detection Engine", null, null, null, null, null,
                Collections.emptyList()
        );

        EngineResultsCollection collection = new EngineResultsCollection(cost, null, null, null, null);
        ExplainabilityReport exp = new ExplainabilityReport(Collections.emptyList(), Collections.emptyList());
        ProjectAssessmentResponse response = new ProjectAssessmentResponse(summary, collection, null, exp);

        when(assessmentRepository.save(any(ProjectRiskAssessment.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProjectRiskAssessment saved = persistenceService.persistAssessment(sampleProject, response);

        assertNotNull(saved);
        assertNull(saved.getVerificationPriorityScore());
        assertEquals("UNKNOWN", saved.getPriorityLevel());
        assertEquals(new BigDecimal("0.200"), saved.getDataCompletenessIndex());
        assertEquals("INSUFFICIENT_DATA", saved.getCompletenessStatus());
        assertTrue(saved.getPrimaryRiskFactors().contains("\"drivers\":[]"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"crossEvidenceTriangulation\":null"));
        assertEquals("[]", saved.getSuggestedFieldCheckpoints());

        assertEquals(1, saved.getEngineResults().size());
        EngineAssessmentResult costResult = saved.getEngineResults().get(0);
        assertEquals("INSUFFICIENT_DATA", costResult.getStatus());
        assertNull(costResult.getScore());
        assertNull(costResult.getConfidence());
        assertEquals("No item rates recorded in measurement books", costResult.getLimitations());
    }

    // -------------------------------------------------------------------------
    // 3. Cross-Evidence Triangulation Flag Precision and Null vs False
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify triangulation persists all flags distinguishing false from null")
    void testCrossEvidenceTriangulation_PreservesDistinctionBetweenFalseAndNull() {
        AssessmentSummary summary = new AssessmentSummary(
                projectId, 50.0, "MODERATE", 0.8, "COMPLETE_EVALUATION",
                OffsetDateTime.now(), "1.0.0", "Test disclaimer"
        );

        CrossEvidenceTriangulation tri = new CrossEvidenceTriangulation(
                true,   // isMbExpenditureSynchronized: true
                false,  // isVisualStageConsistent: false
                null,   // isGeotagWithinTolerance: null
                true,   // duplicateSpatialFound: true
                false,  // costDelayPlausible: false (distinct from null and independent of isMbExpenditureSynchronized!)
                true,   // progressPhotoConsistent: true
                false,  // duplicateBoundarySuspicious: false (distinct from null and independent of duplicateSpatialFound!)
                null    // contractorOvercommitted: null
        );

        ExplainabilityReport exp = new ExplainabilityReport(Collections.emptyList(), Collections.emptyList());
        ProjectAssessmentResponse response = new ProjectAssessmentResponse(summary, null, tri, exp);

        when(assessmentRepository.save(any(ProjectRiskAssessment.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProjectRiskAssessment saved = persistenceService.persistAssessment(sampleProject, response);

        String payload = saved.getPrimaryRiskFactors();
        assertNotNull(payload);
        assertTrue(payload.contains("\"costDelayPlausible\":false"), "Must preserve explicit false");
        assertTrue(payload.contains("\"progressPhotoConsistent\":true"), "Must preserve explicit true");
        assertTrue(payload.contains("\"duplicateBoundarySuspicious\":false"), "Must preserve explicit false independent of duplicateSpatialFound");
        assertTrue(payload.contains("\"contractorOvercommitted\":null"), "Must preserve null without coercing to false");
        assertTrue(payload.contains("\"isMbExpenditureSynchronized\":true"), "Must preserve canonical isMbExpenditureSynchronized");
        assertTrue(payload.contains("\"isVisualStageConsistent\":false"), "Must preserve canonical isVisualStageConsistent");
        assertTrue(payload.contains("\"duplicateSpatialFound\":true"), "Must preserve canonical duplicateSpatialFound");
        assertTrue(payload.contains("\"isGeotagWithinTolerance\":null"), "Must preserve null");
    }

    @Test
    @DisplayName("Verify costDelayPlausible and duplicateBoundarySuspicious are not inferred from other fields")
    void testTriangulation_SemanticsNotDerivedOrInferredFromOtherFields() {
        AssessmentSummary summary = new AssessmentSummary(
                projectId, 50.0, "MODERATE", 0.8, "COMPLETE_EVALUATION",
                OffsetDateTime.now(), "1.0.0", "Test disclaimer"
        );

        // Canonical Python 4-argument constructor: only canonical fields provided
        CrossEvidenceTriangulation tri = new CrossEvidenceTriangulation(
                true,  // isMbExpenditureSynchronized is true
                true,  // isVisualStageConsistent is true
                true,  // isGeotagWithinTolerance is true
                true   // duplicateSpatialFound is true
        );

        // Verify record getters directly:
        assertTrue(tri.isMbExpenditureSynchronized());
        assertTrue(tri.isVisualStageConsistent());
        assertTrue(tri.isGeotagWithinTolerance());
        assertTrue(tri.duplicateSpatialFound());
        assertNull(tri.costDelayPlausible(), "costDelayPlausible must be null, NOT derived from isMbExpenditureSynchronized");
        assertNull(tri.progressPhotoConsistent(), "progressPhotoConsistent must be null");
        assertNull(tri.duplicateBoundarySuspicious(), "duplicateBoundarySuspicious must be null, NOT inferred from duplicateSpatialFound");
        assertNull(tri.contractorOvercommitted(), "contractorOvercommitted must be null");

        ProjectAssessmentResponse response = new ProjectAssessmentResponse(summary, null, tri,
                new ExplainabilityReport(Collections.emptyList(), Collections.emptyList()));

        when(assessmentRepository.save(any(ProjectRiskAssessment.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ProjectRiskAssessment saved = persistenceService.persistAssessment(sampleProject, response);
        String payload = saved.getPrimaryRiskFactors();

        assertTrue(payload.contains("\"costDelayPlausible\":null"), "costDelayPlausible must be null in JSON");
        assertTrue(payload.contains("\"duplicateBoundarySuspicious\":null"), "duplicateBoundarySuspicious must be null in JSON");
        assertTrue(payload.contains("\"progressPhotoConsistent\":null"), "progressPhotoConsistent must be null in JSON");
        assertTrue(payload.contains("\"contractorOvercommitted\":null"), "contractorOvercommitted must be null in JSON");
        assertTrue(payload.contains("\"isMbExpenditureSynchronized\":true"), "isMbExpenditureSynchronized must be true in JSON");
        assertTrue(payload.contains("\"duplicateSpatialFound\":true"), "duplicateSpatialFound must be true in JSON");
    }

    @Test
    @DisplayName("Verify Jackson deserialization handles canonical vs conceptual properties separately")
    void testTriangulation_JacksonSerializationPreservesIndependentKeysAndNullValues() throws Exception {
        // Deserializing canonical Python response (only canonical keys)
        String pythonJson = """
            {
              "isMbExpenditureSynchronized": true,
              "isVisualStageConsistent": false,
              "isGeotagWithinTolerance": null,
              "duplicateSpatialFound": true
            }
            """;
        CrossEvidenceTriangulation canonicalTri = objectMapper.readValue(pythonJson, CrossEvidenceTriangulation.class);
        assertTrue(canonicalTri.isMbExpenditureSynchronized());
        assertFalse(canonicalTri.isVisualStageConsistent());
        assertNull(canonicalTri.isGeotagWithinTolerance());
        assertTrue(canonicalTri.duplicateSpatialFound());
        assertNull(canonicalTri.costDelayPlausible(), "costDelayPlausible must not be populated by isMbExpenditureSynchronized");
        assertNull(canonicalTri.progressPhotoConsistent());
        assertNull(canonicalTri.duplicateBoundarySuspicious(), "duplicateBoundarySuspicious must not be populated by duplicateSpatialFound");
        assertNull(canonicalTri.contractorOvercommitted());

        // Deserializing conceptual properties explicitly
        String conceptualJson = """
            {
              "costDelayPlausible": false,
              "progressPhotoConsistent": true,
              "duplicateBoundarySuspicious": false,
              "contractorOvercommitted": null
            }
            """;
        CrossEvidenceTriangulation conceptualTri = objectMapper.readValue(conceptualJson, CrossEvidenceTriangulation.class);
        assertFalse(conceptualTri.costDelayPlausible());
        assertTrue(conceptualTri.progressPhotoConsistent());
        assertFalse(conceptualTri.duplicateBoundarySuspicious());
        assertNull(conceptualTri.contractorOvercommitted());
        assertNull(conceptualTri.isMbExpenditureSynchronized(), "isMbExpenditureSynchronized must not be populated by costDelayPlausible");
        assertNull(conceptualTri.duplicateSpatialFound(), "duplicateSpatialFound must not be populated by duplicateBoundarySuspicious");
    }

    // -------------------------------------------------------------------------
    // 4. Validation on Null Inputs
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify null project or null project ID throws IllegalArgumentException")
    void testPersistAssessment_NullProjectThrows() {
        ProjectAssessmentResponse response = createFullFiveEngineResponse(projectId, 50.0, "MODERATE", 0.8);

        assertThrows(IllegalArgumentException.class, () -> persistenceService.persistAssessment(null, response));

        Project unpersistedProject = new Project();
        assertThrows(IllegalArgumentException.class, () -> persistenceService.persistAssessment(unpersistedProject, response));

        verifyNoInteractions(assessmentRepository);
    }

    @Test
    @DisplayName("Verify null assessment response or summary throws IllegalArgumentException")
    void testPersistAssessment_NullResponseThrows() {
        assertThrows(IllegalArgumentException.class, () -> persistenceService.persistAssessment(sampleProject, null));

        ProjectAssessmentResponse emptySummary = new ProjectAssessmentResponse(null, null, null, null);
        assertThrows(IllegalArgumentException.class, () -> persistenceService.persistAssessment(sampleProject, emptySummary));

        verifyNoInteractions(assessmentRepository);
    }

    // -------------------------------------------------------------------------
    // 5. Immutable History Queries
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify getAssessmentHistory queries repository with descending timestamp")
    void testGetAssessmentHistory() {
        ProjectRiskAssessment a1 = new ProjectRiskAssessment();
        a1.setId(UUID.randomUUID());
        a1.setProject(sampleProject);
        a1.setAssessmentTimestamp(OffsetDateTime.now());

        ProjectRiskAssessment a2 = new ProjectRiskAssessment();
        a2.setId(UUID.randomUUID());
        a2.setProject(sampleProject);
        a2.setAssessmentTimestamp(OffsetDateTime.now().minusDays(1));

        when(assessmentRepository.findByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId))
                .thenReturn(List.of(a1, a2));

        List<ProjectRiskAssessment> history = persistenceService.getAssessmentHistory(projectId);

        assertEquals(2, history.size());
        assertEquals(a1.getId(), history.get(0).getId());
        assertEquals(a2.getId(), history.get(1).getId());
        verify(assessmentRepository).findByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId);
    }

    @Test
    @DisplayName("Verify getAssessmentHistory with equal timestamps preserves deterministic secondary id ordering")
    void testAssessmentHistory_EqualTimestamps_SecondaryIdSortDeterministic() {
        OffsetDateTime sameTimestamp = OffsetDateTime.now();
        UUID higherId = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");
        UUID lowerId = UUID.fromString("00000000-0000-0000-0000-000000000001");

        ProjectRiskAssessment a1 = new ProjectRiskAssessment();
        a1.setId(higherId);
        a1.setProject(sampleProject);
        a1.setAssessmentTimestamp(sameTimestamp);

        ProjectRiskAssessment a2 = new ProjectRiskAssessment();
        a2.setId(lowerId);
        a2.setProject(sampleProject);
        a2.setAssessmentTimestamp(sameTimestamp);

        when(assessmentRepository.findByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId))
                .thenReturn(List.of(a1, a2));

        List<ProjectRiskAssessment> history = persistenceService.getAssessmentHistory(projectId);

        assertEquals(2, history.size());
        assertEquals(higherId, history.get(0).getId());
        assertEquals(lowerId, history.get(1).getId());
        assertEquals(history.get(0).getAssessmentTimestamp(), history.get(1).getAssessmentTimestamp());
        verify(assessmentRepository).findByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId);
    }

    @Test
    @DisplayName("Verify getLatestAssessment queries top assessment from repository")
    void testGetLatestAssessment() {
        ProjectRiskAssessment latest = new ProjectRiskAssessment();
        latest.setId(UUID.randomUUID());
        latest.setProject(sampleProject);
        latest.setAssessmentTimestamp(OffsetDateTime.now());

        when(assessmentRepository.findTopByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId))
                .thenReturn(Optional.of(latest));

        Optional<ProjectRiskAssessment> result = persistenceService.getLatestAssessment(projectId);

        assertTrue(result.isPresent());
        assertEquals(latest.getId(), result.get().getId());
        verify(assessmentRepository).findTopByProjectIdOrderByAssessmentTimestampDescIdDesc(projectId);
    }

    @Test
    @DisplayName("Verify query methods throw IllegalArgumentException when projectId is null")
    void testNullProjectIdQueriesThrow() {
        assertThrows(IllegalArgumentException.class, () -> persistenceService.getAssessmentHistory(null));
        assertThrows(IllegalArgumentException.class, () -> persistenceService.getLatestAssessment(null));
    }

    @Test
    @DisplayName("Verify persistence correctly attributes authenticated actorId and role in primaryRiskFactors JSON")
    void testPersistAssessment_WithAuthenticatedActorAttribution() {
        when(assessmentRepository.save(any(ProjectRiskAssessment.class)))
                .thenAnswer(inv -> {
                    ProjectRiskAssessment pra = inv.getArgument(0);
                    if (pra.getId() == null) {
                        pra.setId(UUID.randomUUID());
                    }
                    return pra;
                });

        UUID projectId = sampleProject.getId();
        AssessmentSummary summary = new AssessmentSummary(
                projectId, 45.0, "MODERATE", 0.85, "COMPLETE_EVALUATION",
                OffsetDateTime.now(), "1.0.0", "Disclaimer"
        );
        EngineResultsCollection engineResults = new EngineResultsCollection(null, null, null, null, null);
        CrossEvidenceTriangulation triangulation = new CrossEvidenceTriangulation(true, true, true, false);
        ExplainabilityReport explainability = new ExplainabilityReport(
                List.of(new PrimaryRiskDriver("Cost Divergence", "+10.0 pts", "Elevated spend", Collections.emptyList(), Collections.emptyList(), Collections.emptyList())),
                Collections.emptyList()
        );
        ProjectAssessmentResponse response = new ProjectAssessmentResponse(summary, engineResults, triangulation, explainability);

        ProjectRiskAssessment saved = persistenceService.persistAssessment(
                sampleProject, response, "usr_audit_actor_123", "RISK_ANALYST"
        );

        assertNotNull(saved);
        assertNotNull(saved.getPrimaryRiskFactors());
        assertTrue(saved.getPrimaryRiskFactors().contains("\"triggeredBy\":{\"actorId\":\"usr_audit_actor_123\",\"role\":\"RISK_ANALYST\"}"));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"drivers\":[{\"factor\":\"Cost Divergence\""));
        assertTrue(saved.getPrimaryRiskFactors().contains("\"isMbExpenditureSynchronized\":true"));
    }
}
