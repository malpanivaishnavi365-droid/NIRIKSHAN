package com.nirikshan.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nirikshan.client.AiServiceClient;
import com.nirikshan.client.dto.*;
import com.nirikshan.client.exception.*;
import com.nirikshan.entity.Project;
import com.nirikshan.entity.ProjectRiskAssessment;
import com.nirikshan.exception.AssessmentNotFoundException;
import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.mapper.AssessmentResponseMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ProjectAssessmentServiceTest {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);

    @Mock
    private ProjectAssessmentPreparationService preparationService;

    @Mock
    private AiServiceClient aiServiceClient;

    @Mock
    private AssessmentPersistenceService persistenceService;

    @Spy
    private AssessmentResponseMapper responseMapper = new AssessmentResponseMapper(new ObjectMapper());

    @InjectMocks
    private ProjectAssessmentService assessmentService;

    private Project sampleProject;
    private UUID projectId;
    private ProjectAssessmentRequest sampleRequest;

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

        AssessmentContext ctx = new AssessmentContext(projectId, "MPLADS-2024-VNS-001", "MANUAL_ASSESSMENT", "1.0.0");
        ProjectMasterInput master = new ProjectMasterInput(
                sampleProject.getTitle(), sampleProject.getDescription(), "ROADS", "Varanasi", "Uttar Pradesh",
                new Coordinates(25.4851, 82.8122, "EXACT_GPS"), new ProximityThresholds(50, 100, 250)
        );
        FinancialsInput fin = new FinancialsInput(1500000.0, 1200000.0, null, 80.0);
        sampleRequest = new ProjectAssessmentRequest(ctx, master, fin, Collections.emptyList(),
                Collections.emptyList(), null, null, Collections.emptyList(), Collections.emptyList());
    }

    private ProjectAssessmentResponse createMockResponse(UUID projId, Double score, String level, Double dci) {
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
                "EVALUATED", 62.0, 0.85, null, null,
                List.of("ev-mb-1"), Collections.emptyList(), Collections.emptyList(),
                "Cost Anomaly Detection Engine", "NORMAL_COST_ALIGNMENT", null, null, null, null,
                Collections.emptyList()
        );

        DuplicateDetectionEngineResult dup = new DuplicateDetectionEngineResult(
                "EVALUATED", 73.31, 0.80, null, null,
                Collections.emptyList(), List.of("cand-proj-1"), Collections.emptyList(),
                "Duplicate Project Detection Engine", "POTENTIAL_DUPLICATE_SCOPE", null, 1, 73.31, 45.2, null, null, null,
                Collections.emptyList()
        );

        DelayPredictionEngineResult delay = new DelayPredictionEngineResult(
                "EVALUATED", 38.97, 0.75, null, null,
                Collections.emptyList(), Collections.emptyList(), List.of("cont-1"),
                "Delay Prediction Engine", "ON_SCHEDULE", null, null, null, null,
                Collections.emptyList()
        );

        ProgressExpenditureEngineResult progress = new ProgressExpenditureEngineResult(
                "EVALUATED", 64.14, 0.88, null, null,
                List.of("ev-mb-1"), Collections.emptyList(), Collections.emptyList(),
                "Progress-Expenditure Consistency Engine", "PROGRESS_SPEND_ALIGNED", null, 0.16, null, null, null,
                Collections.emptyList()
        );

        VisualEvidenceEngineResult visual = new VisualEvidenceEngineResult(
                "EVALUATED", 0.0, 0.70, null, null,
                List.of("ev-photo-1"), Collections.emptyList(), Collections.emptyList(),
                "Photo Metadata & Reported-Stage Consistency Engine", "STAGE_PROGRESS_ALIGNED", null,
                0.0, 0.0, 0.0, 0.0, null, null, null,
                Collections.emptyList()
        );

        EngineResultsCollection collection = new EngineResultsCollection(cost, dup, delay, progress, visual);
        CrossEvidenceTriangulation tri = new CrossEvidenceTriangulation(true, true, true, true, null);
        ExplainabilityReport exp = new ExplainabilityReport(
                List.of(new PrimaryRiskDriver("Duplicate Scope", "+18.3 pts", "High overlap", Collections.emptyList(), Collections.emptyList(), Collections.emptyList())),
                List.of(new SuggestedFieldCheckpoint("Execute physical boundary check", null))
        );

        return new ProjectAssessmentResponse(summary, collection, tri, exp);
    }

    // -------------------------------------------------------------------------
    // 1. Successful Assessment Flow with Read/Write Transaction Separation
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify successful end-to-end assessment orchestration: read prep -> HTTP AI call -> write persist")
    void testSuccessfulAssessmentFlow() {
        PreparedAssessmentContext prepContext = new PreparedAssessmentContext(sampleProject, sampleRequest);
        when(preparationService.prepareAssessment(projectId, "MANUAL_ASSESSMENT")).thenReturn(prepContext);

        ProjectAssessmentResponse mockResponse = createMockResponse(projectId, 49.40, "MODERATE", 1.0);
        when(aiServiceClient.assessProject(eq(sampleRequest), any(UUID.class))).thenReturn(mockResponse);

        ProjectAssessmentResponse response = assessmentService.assessProject(projectId);

        assertNotNull(response);
        assertEquals(projectId, response.assessmentSummary().projectId());
        assertEquals(49.40, response.assessmentSummary().verificationPriorityScore());
        assertEquals("MODERATE", response.assessmentSummary().priorityLevel());
        assertEquals(1.0, response.assessmentSummary().dataCompletenessIndex());

        // Verify order: preparation -> AI HTTP call -> persistence
        InOrder inOrder = inOrder(preparationService, aiServiceClient, persistenceService);
        inOrder.verify(preparationService).prepareAssessment(projectId, "MANUAL_ASSESSMENT");
        inOrder.verify(aiServiceClient).assessProject(eq(sampleRequest), any(UUID.class));
        inOrder.verify(persistenceService).persistAssessment(sampleProject, mockResponse);
    }

    // -------------------------------------------------------------------------
    // 2. Project Not Found Throws ProjectNotFoundException
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify non-existent project ID throws ProjectNotFoundException")
    void testProjectNotFoundThrowsException() {
        UUID unknownId = UUID.randomUUID();
        when(preparationService.prepareAssessment(unknownId, "MANUAL_ASSESSMENT"))
                .thenThrow(new ProjectNotFoundException(unknownId));

        ProjectNotFoundException ex = assertThrows(
                ProjectNotFoundException.class,
                () -> assessmentService.assessProject(unknownId)
        );

        assertEquals(unknownId, ex.getProjectId());
        verifyNoInteractions(aiServiceClient);
        verifyNoInteractions(persistenceService);
    }

    // -------------------------------------------------------------------------
    // 3. Null Project ID Throws IllegalArgumentException
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify null project ID throws IllegalArgumentException")
    void testNullProjectIdThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> assessmentService.assessProject(null));
        verifyNoInteractions(preparationService);
        verifyNoInteractions(aiServiceClient);
        verifyNoInteractions(persistenceService);
    }

    // -------------------------------------------------------------------------
    // 4. AI Service Connection Failure Propagated (Zero Partial DB Write)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify AI service connection failure propagates exception without persisting")
    void testAiServiceConnectionFailurePropagated() {
        PreparedAssessmentContext prepContext = new PreparedAssessmentContext(sampleProject, sampleRequest);
        UUID correlationId = UUID.randomUUID();
        when(preparationService.prepareAssessment(projectId, "MANUAL")).thenReturn(prepContext);
        when(aiServiceClient.assessProject(eq(sampleRequest), eq(correlationId)))
                .thenThrow(new AiServiceConnectionException("Failed to connect", correlationId, new RuntimeException("Connection refused")));

        assertThrows(
                AiServiceConnectionException.class,
                () -> assessmentService.assessProject(projectId, "MANUAL", correlationId)
        );

        verify(preparationService).prepareAssessment(projectId, "MANUAL");
        verify(aiServiceClient).assessProject(eq(sampleRequest), eq(correlationId));
        verifyNoInteractions(persistenceService);
    }

    // -------------------------------------------------------------------------
    // 5. AI Service Timeout Failure Propagated (Zero Partial DB Write)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify AI service timeout failure propagates exception without persisting")
    void testAiServiceTimeoutFailurePropagated() {
        PreparedAssessmentContext prepContext = new PreparedAssessmentContext(sampleProject, sampleRequest);
        UUID correlationId = UUID.randomUUID();
        when(preparationService.prepareAssessment(projectId, "TRIGGER_BILL")).thenReturn(prepContext);
        when(aiServiceClient.assessProject(eq(sampleRequest), eq(correlationId)))
                .thenThrow(new AiServiceTimeoutException("AI service timed out after 5000ms", correlationId, null));

        assertThrows(
                AiServiceTimeoutException.class,
                () -> assessmentService.assessProject(projectId, "TRIGGER_BILL", correlationId)
        );

        verify(preparationService).prepareAssessment(projectId, "TRIGGER_BILL");
        verify(aiServiceClient).assessProject(eq(sampleRequest), eq(correlationId));
        verifyNoInteractions(persistenceService);
    }

    // -------------------------------------------------------------------------
    // 6. Explicit Correlation ID and Trigger Type Passed Through
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify explicit correlation ID and trigger type are passed through pipeline")
    void testExplicitCorrelationIdPassedThrough() {
        PreparedAssessmentContext prepContext = new PreparedAssessmentContext(sampleProject, sampleRequest);
        UUID customCorrelationId = UUID.randomUUID();
        when(preparationService.prepareAssessment(projectId, "EXPLICIT_TEST")).thenReturn(prepContext);

        ProjectAssessmentResponse mockResponse = createMockResponse(projectId, 20.41, "LOW", 0.75);
        when(aiServiceClient.assessProject(eq(sampleRequest), eq(customCorrelationId))).thenReturn(mockResponse);

        ProjectAssessmentResponse response = assessmentService.assessProject(projectId, "EXPLICIT_TEST", customCorrelationId);

        assertNotNull(response);
        assertEquals(20.41, response.assessmentSummary().verificationPriorityScore());
        verify(preparationService).prepareAssessment(projectId, "EXPLICIT_TEST");
        verify(aiServiceClient).assessProject(sampleRequest, customCorrelationId);
        verify(persistenceService).persistAssessment(sampleProject, mockResponse);
    }

    // -------------------------------------------------------------------------
    // 7. Assessment History Retrieval
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify getAssessmentHistory returns historical assessments newest first")
    void testGetAssessmentHistory_Success() {
        ProjectRiskAssessment a1 = new ProjectRiskAssessment();
        a1.setId(UUID.randomUUID());
        a1.setProject(sampleProject);
        a1.setAssessmentTimestamp(OffsetDateTime.now().minusDays(1));
        a1.setVerificationPriorityScore(new BigDecimal("75.00"));
        a1.setPriorityLevel("HIGH");
        a1.setCompletenessStatus("COMPLETE");

        ProjectRiskAssessment a2 = new ProjectRiskAssessment();
        a2.setId(UUID.randomUUID());
        a2.setProject(sampleProject);
        a2.setAssessmentTimestamp(OffsetDateTime.now().minusDays(7));
        a2.setVerificationPriorityScore(new BigDecimal("40.00"));
        a2.setPriorityLevel("MODERATE");
        a2.setCompletenessStatus("COMPLETE");

        when(persistenceService.getAssessmentHistory(projectId)).thenReturn(List.of(a1, a2));

        List<HistoricalAssessmentResponse> history = assessmentService.getAssessmentHistory(projectId);

        assertNotNull(history);
        assertEquals(2, history.size());
        assertEquals(a1.getId(), history.get(0).id());
        assertEquals(75.00, history.get(0).verificationPriorityScore());
        assertEquals(a2.getId(), history.get(1).id());
        assertEquals(40.00, history.get(1).verificationPriorityScore());
        verify(persistenceService).getAssessmentHistory(projectId);
    }

    @Test
    @DisplayName("Verify getAssessmentHistory preserves deterministic secondary ordering when timestamps are identical")
    void testGetAssessmentHistory_EqualTimestamps_PreservesSecondaryOrder() {
        OffsetDateTime identicalTime = OffsetDateTime.now();
        UUID higherId = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");
        UUID lowerId = UUID.fromString("00000000-0000-0000-0000-000000000001");

        ProjectRiskAssessment a1 = new ProjectRiskAssessment();
        a1.setId(higherId);
        a1.setProject(sampleProject);
        a1.setAssessmentTimestamp(identicalTime);
        a1.setVerificationPriorityScore(new BigDecimal("75.00"));

        ProjectRiskAssessment a2 = new ProjectRiskAssessment();
        a2.setId(lowerId);
        a2.setProject(sampleProject);
        a2.setAssessmentTimestamp(identicalTime);
        a2.setVerificationPriorityScore(new BigDecimal("40.00"));

        when(persistenceService.getAssessmentHistory(projectId)).thenReturn(List.of(a1, a2));

        List<HistoricalAssessmentResponse> history = assessmentService.getAssessmentHistory(projectId);

        assertNotNull(history);
        assertEquals(2, history.size());
        assertEquals(higherId, history.get(0).id());
        assertEquals(lowerId, history.get(1).id());
        assertEquals(history.get(0).assessmentTimestamp(), history.get(1).assessmentTimestamp());
        verify(persistenceService).getAssessmentHistory(projectId);
    }

    @Test
    @DisplayName("Verify getAssessmentHistory returns empty list when no assessments exist")
    void testGetAssessmentHistory_Empty() {
        when(persistenceService.getAssessmentHistory(projectId)).thenReturn(Collections.emptyList());

        List<HistoricalAssessmentResponse> history = assessmentService.getAssessmentHistory(projectId);

        assertNotNull(history);
        assertTrue(history.isEmpty());
        verify(persistenceService).getAssessmentHistory(projectId);
    }

    @Test
    @DisplayName("Verify getAssessmentHistory throws IllegalArgumentException when projectId is null")
    void testGetAssessmentHistory_NullProjectIdThrows() {
        assertThrows(IllegalArgumentException.class, () -> assessmentService.getAssessmentHistory(null));
        verifyNoInteractions(persistenceService);
    }

    // -------------------------------------------------------------------------
    // 8. Latest Assessment Retrieval
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify getLatestAssessment returns latest persisted assessment DTO")
    void testGetLatestAssessment_Success() {
        ProjectRiskAssessment latest = new ProjectRiskAssessment();
        latest.setId(UUID.randomUUID());
        latest.setProject(sampleProject);
        latest.setAssessmentTimestamp(OffsetDateTime.now());
        latest.setVerificationPriorityScore(new BigDecimal("85.50"));
        latest.setPriorityLevel("HIGH");
        latest.setCompletenessStatus("COMPLETE");

        when(persistenceService.getLatestAssessment(projectId)).thenReturn(Optional.of(latest));

        HistoricalAssessmentResponse response = assessmentService.getLatestAssessment(projectId);

        assertNotNull(response);
        assertEquals(latest.getId(), response.id());
        assertEquals(85.50, response.verificationPriorityScore());
        assertEquals("HIGH", response.priorityLevel());
        verify(persistenceService).getLatestAssessment(projectId);
    }

    @Test
    @DisplayName("Verify getLatestAssessment throws AssessmentNotFoundException when no assessment exists")
    void testGetLatestAssessment_NotFound_Throws() {
        when(persistenceService.getLatestAssessment(projectId)).thenReturn(Optional.empty());

        assertThrows(AssessmentNotFoundException.class, () -> assessmentService.getLatestAssessment(projectId));
        verify(persistenceService).getLatestAssessment(projectId);
    }

    @Test
    @DisplayName("Verify getLatestAssessment throws IllegalArgumentException when projectId is null")
    void testGetLatestAssessment_NullProjectIdThrows() {
        assertThrows(IllegalArgumentException.class, () -> assessmentService.getLatestAssessment(null));
        verifyNoInteractions(persistenceService);
    }
}
