package com.nirikshan.client;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.nirikshan.client.dto.*;
import com.nirikshan.client.exception.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.net.URI;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class AiServiceClientTest {

    private static final String BASE_URL = "http://localhost:8000";
    private static final String ASSESS_ENDPOINT = BASE_URL + "/api/v1/ai/assess-project";

    private RestClient.Builder restClientBuilder;
    private MockRestServiceServer mockServer;
    private AiServiceClient client;
    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());

        restClientBuilder = RestClient.builder().baseUrl(BASE_URL);
        mockServer = MockRestServiceServer.bindTo(restClientBuilder).build();
        RestClient restClient = restClientBuilder.build();
        client = new AiServiceClient(restClient, BASE_URL, 5000);
    }

    private ProjectAssessmentRequest createSampleRequest(UUID projectId, String workCode) {
        AssessmentContext ctx = new AssessmentContext(
                projectId,
                workCode,
                "RUNNING_BILL_SUBMISSION",
                "1.0.0-synthetic-baseline"
        );

        Coordinates coords = new Coordinates(25.4851, 82.8122, "EXACT_GPS");
        ProximityThresholds prox = new ProximityThresholds(50, 100, 250);

        ProjectMasterInput master = new ProjectMasterInput(
                "Construction of CC Road in Baragaon",
                "500-meter concrete road with M20 nominal mix",
                "ROADS",
                "Varanasi",
                "Uttar Pradesh",
                coords,
                prox
        );

        FinancialsInput financials = new FinancialsInput(
                1500000.0,
                1200000.0,
                450000.0,
                80.0
        );

        CostAnalysisItemInput costItem = new CostAnalysisItemInput(
                "ev-mb-entry-1",
                "PWD-ROAD-CC-04",
                "Cement Concrete M20",
                "M20_CONCRETE",
                2022,
                320.5,
                "cum",
                5800.0,
                "Varanasi_Plain",
                new PeerGroupStatisticsInput(
                        142, 4920.0, 310.5, 4910.0, 4770.0, 5070.0,
                        "2024-2025", "Exact code match", "Robust cohort"
                )
        );

        DuplicateCandidateProjectInput cand = new DuplicateCandidateProjectInput(
                "cand-proj-9021",
                "MPLADS-2022-VNS-0118",
                "Pavement of CC road near Baragaon",
                "Road works in Baragaon",
                "ROADS",
                coords,
                2022
        );

        TimelineInput timeline = new TimelineInput(
                LocalDate.of(2023, 1, 15),
                LocalDate.of(2023, 2, 20),
                LocalDate.of(2023, 8, 20),
                null,
                LocalDate.of(2024, 3, 1),
                List.of(6, 7, 8, 9)
        );

        ReportedContractorRecordInput contractor = new ReportedContractorRecordInput(
                "cont-001",
                "M/s Purvanchal Infra",
                3,
                0.15,
                18.5
        );

        PhotoEvidenceInput photo = new PhotoEvidenceInput(
                "ev-photo-001",
                "SURFACE_PAVING",
                "a1b2c3d4e5f60718",
                new ExifMetadataInput(25.4851, 82.8122, "2024-02-15T10:30:00Z", "Samsung SM-G991B", 1)
        );

        HistoricalPhotoRecordInput histPhoto = new HistoricalPhotoRecordInput(
                "hist-ev-001",
                "cand-proj-9021",
                "MPLADS-2022-VNS-0118",
                "f8e7d6c5b4a30219",
                "SURFACE_PAVING",
                "2022-11-10"
        );

        return new ProjectAssessmentRequest(
                ctx,
                master,
                financials,
                List.of(costItem),
                List.of(cand),
                timeline,
                contractor,
                List.of(photo),
                List.of(histPhoto)
        );
    }

    private String createSampleJsonResponse(UUID projectId, Double score, String level, Double dci, String completenessStatus) {
        return """
        {
          "assessmentSummary": {
            "projectId": "%s",
            "verificationPriorityScore": %s,
            "priorityLevel": "%s",
            "dataCompletenessIndex": %s,
            "completenessStatus": "%s",
            "evaluatedAt": "2026-11-18T12:00:00Z",
            "modelVersion": "1.0.0-synthetic-baseline",
            "disclaimer": "Illustrative synthetic assessment."
          },
          "engineResults": {
            "costAnomaly": {
              "status": "EVALUATED",
              "score": 62.0,
              "confidence": 0.85,
              "confidenceNote": "High sample peer group",
              "limitations": "Linear extrapolation",
              "supportingEvidenceRefs": ["ev-mb-entry-1"],
              "supportingProjectRefs": [],
              "supportingRecordRefs": [],
              "engineName": "Cost Anomaly Detection Engine",
              "findingCategory": "ELEVATED_UNIT_RATE",
              "explanation": "Claimed rate deviates from peer group mean",
              "findings": [
                {
                  "evidenceRef": "ev-mb-entry-1",
                  "itemCode": "PWD-ROAD-CC-04",
                  "category": "ELEVATED_UNIT_RATE",
                  "explanation": "Observed rate 5800.0 exceeds cohort mean 4920.0",
                  "observedRate": 5800.0,
                  "cohortMeanRate": 4920.0,
                  "cohortStdDev": 310.5,
                  "zScore": 2.83,
                  "deviationPct": 17.89,
                  "quantity": 320.5,
                  "unitOfMeasure": "cum",
                  "computedAmount": 1858900.0,
                  "comparisonBasis": "PWD SoR 2022 Varanasi Cohort",
                  "verificationRecommendation": "Verify MB folios and raw material invoices"
                }
              ]
            },
            "duplicateRisk": {
              "status": "EVALUATED",
              "score": 73.31,
              "confidence": 0.80,
              "supportingEvidenceRefs": [],
              "supportingProjectRefs": ["cand-proj-9021"],
              "supportingRecordRefs": [],
              "engineName": "Duplicate Project Detection Engine",
              "findingCategory": "POTENTIAL_DUPLICATE_SCOPE",
              "screenedCandidatesCount": 1,
              "highestRiskScore": 73.31,
              "closestDistanceMeters": 45.2,
              "findings": [
                {
                  "candidateProjectId": "cand-proj-9021",
                  "workCode": "MPLADS-2022-VNS-0118",
                  "candidateTitle": "Pavement of CC road near Baragaon",
                  "candidateCategory": "ROADS",
                  "spatialDistanceMeters": 45.2,
                  "spatialProximityBand": "STRICT_POINT",
                  "textualSimilarityScore": 0.82,
                  "categoryMatch": true,
                  "matchCategory": "POTENTIAL_DUPLICATE_SCOPE",
                  "matchRiskScore": 73.31,
                  "explanation": "High spatial overlap and title similarity",
                  "humanVerificationRecommendation": "Execute physical boundary inspection"
                }
              ]
            },
            "delayRisk": {
              "status": "EVALUATED",
              "score": 38.97,
              "confidence": 0.75,
              "supportingEvidenceRefs": [],
              "supportingProjectRefs": [],
              "supportingRecordRefs": ["cont-001"],
              "engineName": "Delay Prediction Engine",
              "findingCategory": "MODERATE_SCHEDULE_RISK",
              "findings": [
                {
                  "category": "MODERATE_SCHEDULE_RISK",
                  "explanation": "Elapsed time exceeds milestone ratio",
                  "daysElapsed": 375,
                  "totalAllocatedDays": 180,
                  "scheduleProgressRatio": 2.08,
                  "observedMilestonePct": 80.0,
                  "slippageDaysEstimate": 45.0,
                  "contractorActiveWorkload": 3,
                  "contractorPastDelayAvgDays": 18.5,
                  "verificationRecommendation": "Review contractor manpower and critical path"
                }
              ]
            },
            "progressSpendDivergence": {
              "status": "EVALUATED",
              "score": 64.14,
              "confidence": 0.88,
              "supportingEvidenceRefs": ["ev-mb-entry-1"],
              "supportingProjectRefs": [],
              "supportingRecordRefs": [],
              "engineName": "Progress-Expenditure Consistency Engine",
              "findingCategory": "EXPENDITURE_LEADS_PROGRESS",
              "divergenceIndex": 0.16,
              "findings": [
                {
                  "category": "EXPENDITURE_LEADS_PROGRESS",
                  "explanation": "Expenditure ratio 0.80 leads progress ratio 0.64",
                  "sanctionedAmount": 1500000.0,
                  "cumulativeExpenditure": 1200000.0,
                  "expenditureRatio": 0.80,
                  "claimedMilestonePct": 64.0,
                  "progressRatio": 0.64,
                  "divergenceIndex": 0.16,
                  "verificationRecommendation": "Inspect measurement book reconciliation"
                }
              ]
            },
            "visualEvidence": {
              "status": "EVALUATED",
              "score": 0.0,
              "confidence": 0.70,
              "supportingEvidenceRefs": ["ev-photo-001"],
              "supportingProjectRefs": [],
              "supportingRecordRefs": [],
              "engineName": "Photo Metadata & Reported-Stage Consistency Engine",
              "findingCategory": "STAGE_PROGRESS_ALIGNED",
              "trackAMetadataDiscrepancyScore": 0.0,
              "trackBStageDiscrepancyScore": 0.0,
              "trackAMetadataConsistencyScore": 0.0,
              "trackBStageClassificationScore": 0.0,
              "findings": [
                {
                  "evidenceRef": "ev-photo-001",
                  "category": "GEOTAG_VERIFIED_ON_SITE",
                  "explanation": "Photo coordinates within 15m of site centroid",
                  "claimedStage": "SURFACE_PAVING",
                  "claimedMilestonePct": 80.0,
                  "spatialDistanceMeters": 14.8,
                  "humanVerificationRecommendation": "Photo verified on site"
                }
              ]
            }
          },
          "crossEvidenceTriangulation": {
            "isMbExpenditureSynchronized": true,
            "isVisualStageConsistent": true,
            "isGeotagWithinTolerance": true,
            "duplicateSpatialFound": true
          },
          "explainability": {
            "primaryRiskDrivers": [
              {
                "factor": "High Spatial Proximity and Textual Scope Overlap",
                "impact": "+18.3 pts",
                "description": "Project matches candidate MPLADS-2022-VNS-0118",
                "supportingEvidenceRefs": [],
                "supportingProjectRefs": ["cand-proj-9021"],
                "supportingRecordRefs": []
              }
            ],
            "suggestedFieldCheckpoints": [
              {
                "checkpoint": "Execute physical boundary inspection to confirm distinct civil works",
                "targetEvidenceRef": null
              }
            ]
          }
        }
        """.formatted(projectId, score != null ? score.toString() : "null", level, dci != null ? dci.toString() : "null", completenessStatus);
    }

    // -------------------------------------------------------------------------
    // 1. Successful Request Serialization & Response Deserialization
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify successful request serialization, response deserialization, and all 5 engines")
    void testSuccessfulAssessment() {
        UUID projectId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        ProjectAssessmentRequest request = createSampleRequest(projectId, "MPLADS-2024-VNS-001");

        String mockResponseBody = createSampleJsonResponse(projectId, 49.40, "MODERATE", 1.0, "COMPLETE_EVALUATION");

        mockServer.expect(requestTo(ASSESS_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(AiServiceClient.CORRELATION_ID_HEADER, correlationId.toString()))
                .andExpect(header("Content-Type", "application/json"))
                .andExpect(jsonPath("$.assessmentContext.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.assessmentContext.workCode").value("MPLADS-2024-VNS-001"))
                .andExpect(jsonPath("$.financials.sanctionedAmount").value(1500000.0))
                .andExpect(jsonPath("$.costAnalysisItems[0].sorItemCode").value("PWD-ROAD-CC-04"))
                .andExpect(jsonPath("$.duplicateCandidateProjects[0].workCode").value("MPLADS-2022-VNS-0118"))
                .andExpect(jsonPath("$.photoEvidence[0].pHash").value("a1b2c3d4e5f60718"))
                .andRespond(withSuccess(mockResponseBody, MediaType.APPLICATION_JSON));

        ProjectAssessmentResponse response = client.assessProject(request, correlationId);

        mockServer.verify();

        assertNotNull(response, "Response must not be null");
        assertNotNull(response.assessmentSummary());
        assertEquals(projectId, response.assessmentSummary().projectId());
        assertEquals(49.40, response.assessmentSummary().verificationPriorityScore());
        assertEquals("MODERATE", response.assessmentSummary().priorityLevel());
        assertEquals(1.0, response.assessmentSummary().dataCompletenessIndex());
        assertEquals("COMPLETE_EVALUATION", response.assessmentSummary().completenessStatus());

        // Verify all 5 engine results are present and typed
        EngineResultsCollection engines = response.engineResults();
        assertNotNull(engines);

        assertEquals("EVALUATED", engines.costAnomaly().status());
        assertEquals(62.0, engines.costAnomaly().score());
        assertEquals(1, engines.costAnomaly().findings().size());

        assertEquals("EVALUATED", engines.duplicateRisk().status());
        assertEquals(73.31, engines.duplicateRisk().score());
        assertEquals("cand-proj-9021", engines.duplicateRisk().findings().get(0).candidateProjectId());

        assertEquals("EVALUATED", engines.delayRisk().status());
        assertEquals(38.97, engines.delayRisk().score());

        assertEquals("EVALUATED", engines.progressSpendDivergence().status());
        assertEquals(64.14, engines.progressSpendDivergence().score());
        assertEquals(0.16, engines.progressSpendDivergence().divergenceIndex());

        assertEquals("EVALUATED", engines.visualEvidence().status());
        assertEquals(0.0, engines.visualEvidence().score());
        assertEquals(1, engines.visualEvidence().findings().size());

        // Verify triangulation and explainability
        assertNotNull(response.crossEvidenceTriangulation());
        assertTrue(response.crossEvidenceTriangulation().duplicateSpatialFound());
        assertTrue(response.crossEvidenceTriangulation().isGeotagWithinTolerance());

        assertNotNull(response.explainability());
        assertEquals(1, response.explainability().primaryRiskDrivers().size());
        assertEquals("+18.3 pts", response.explainability().primaryRiskDrivers().get(0).impact());
        assertEquals(1, response.explainability().suggestedFieldCheckpoints().size());
    }

    // -------------------------------------------------------------------------
    // 2. Correlation ID Header Verification (Auto-generated)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify auto-generation of X-Correlation-ID header when not explicitly provided")
    void testAutoGeneratedCorrelationIdHeader() {
        UUID projectId = UUID.randomUUID();
        ProjectAssessmentRequest request = createSampleRequest(projectId, "MPLADS-2024-VNS-002");
        String mockResponseBody = createSampleJsonResponse(projectId, 20.41, "LOW", 0.75, "COMPLETE_EVALUATION");

        mockServer.expect(requestTo(ASSESS_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(req -> {
                    String correlationIdHeader = req.getHeaders().getFirst(AiServiceClient.CORRELATION_ID_HEADER);
                    assertNotNull(correlationIdHeader, "X-Correlation-ID header must be present");
                    assertDoesNotThrow(() -> UUID.fromString(correlationIdHeader), "X-Correlation-ID must be a valid UUID");
                })
                .andRespond(withSuccess(mockResponseBody, MediaType.APPLICATION_JSON));

        ProjectAssessmentResponse response = client.assessProject(request);

        mockServer.verify();
        assertNotNull(response);
        assertEquals(20.41, response.assessmentSummary().verificationPriorityScore());
    }

    // -------------------------------------------------------------------------
    // 3. Nullable Scores and INSUFFICIENT_DATA Handling
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify preservation of null verificationPriorityScore and INSUFFICIENT_DATA status")
    void testNullableScoresAndInsufficientData() {
        UUID projectId = UUID.randomUUID();
        ProjectAssessmentRequest request = createSampleRequest(projectId, "MPLADS-2024-VNS-INSUFFICIENT");

        String jsonWithNullScore = """
        {
          "assessmentSummary": {
            "projectId": "%s",
            "verificationPriorityScore": null,
            "priorityLevel": "NOT_EVALUATED",
            "dataCompletenessIndex": 0.0,
            "completenessStatus": "INSUFFICIENT_EVIDENCE_FIELD_VERIFICATION_RECOMMENDED",
            "evaluatedAt": "2026-11-18T12:00:00Z",
            "modelVersion": "1.0.0-synthetic-baseline",
            "disclaimer": "Illustrative."
          },
          "engineResults": {
            "costAnomaly": {
              "status": "INSUFFICIENT_DATA",
              "score": null,
              "confidence": null,
              "findings": []
            },
            "duplicateRisk": {
              "status": "INSUFFICIENT_DATA",
              "score": null,
              "confidence": null,
              "findings": []
            },
            "delayRisk": {
              "status": "INSUFFICIENT_DATA",
              "score": null,
              "confidence": null,
              "findings": []
            },
            "progressSpendDivergence": {
              "status": "INSUFFICIENT_DATA",
              "score": null,
              "confidence": null,
              "findings": []
            },
            "visualEvidence": {
              "status": "INSUFFICIENT_DATA",
              "score": null,
              "confidence": null,
              "findings": []
            }
          },
          "crossEvidenceTriangulation": {
            "isMbExpenditureSynchronized": null,
            "isVisualStageConsistent": null,
            "isGeotagWithinTolerance": null,
            "duplicateSpatialFound": null
          },
          "explainability": {
            "primaryRiskDrivers": [],
            "suggestedFieldCheckpoints": []
          }
        }
        """.formatted(projectId);

        mockServer.expect(requestTo(ASSESS_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(jsonWithNullScore, MediaType.APPLICATION_JSON));

        ProjectAssessmentResponse response = client.assessProject(request);

        mockServer.verify();
        assertNotNull(response);
        assertNull(response.assessmentSummary().verificationPriorityScore(), "verificationPriorityScore must be null");
        assertEquals("NOT_EVALUATED", response.assessmentSummary().priorityLevel());
        assertEquals(0.0, response.assessmentSummary().dataCompletenessIndex());
        assertEquals("INSUFFICIENT_DATA", response.engineResults().costAnomaly().status());
        assertNull(response.engineResults().costAnomaly().score());
    }

    // -------------------------------------------------------------------------
    // 4. HTTP 4xx Client Error Handling
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify HTTP 422 Unprocessable Entity produces AiServiceResponseException")
    void testHttp4xxClientError() {
        UUID projectId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        ProjectAssessmentRequest request = createSampleRequest(projectId, "MPLADS-2024-VNS-ERR400");

        String errorBody = "{\"detail\": [{\"loc\": [\"body\", \"projectMaster\"], \"msg\": \"field required\"}]}";

        mockServer.expect(requestTo(ASSESS_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(HttpStatus.UNPROCESSABLE_ENTITY)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(errorBody));

        AiServiceResponseException ex = assertThrows(
                AiServiceResponseException.class,
                () -> client.assessProject(request, correlationId)
        );

        mockServer.verify();
        assertEquals(422, ex.getStatusCode());
        assertEquals(correlationId, ex.getCorrelationId());
        assertTrue(ex.getResponseBody().contains("field required"));
    }

    // -------------------------------------------------------------------------
    // 5. HTTP 5xx Server Error Handling
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify HTTP 500 Internal Server Error produces AiServiceResponseException")
    void testHttp5xxServerError() {
        UUID projectId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        ProjectAssessmentRequest request = createSampleRequest(projectId, "MPLADS-2024-VNS-ERR500");

        mockServer.expect(requestTo(ASSESS_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withServerError().body("Engine orchestrator crashed: division by zero"));

        AiServiceResponseException ex = assertThrows(
                AiServiceResponseException.class,
                () -> client.assessProject(request, correlationId)
        );

        mockServer.verify();
        assertEquals(500, ex.getStatusCode());
        assertEquals(correlationId, ex.getCorrelationId());
        assertTrue(ex.getResponseBody().contains("division by zero"));
    }

    // -------------------------------------------------------------------------
    // 6. Malformed JSON Response Handling
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify malformed JSON syntax produces AiServiceMalformedResponseException")
    void testMalformedJsonResponse() {
        UUID projectId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        ProjectAssessmentRequest request = createSampleRequest(projectId, "MPLADS-2024-VNS-MALFORMED");

        mockServer.expect(requestTo(ASSESS_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"assessmentSummary\": { broken json ...", MediaType.APPLICATION_JSON));

        AiServiceMalformedResponseException ex = assertThrows(
                AiServiceMalformedResponseException.class,
                () -> client.assessProject(request, correlationId)
        );

        mockServer.verify();
        assertEquals(correlationId, ex.getCorrelationId());
        assertTrue(ex.getMessage().contains("process or deserialise"));
    }

    // -------------------------------------------------------------------------
    // 7. Incomplete Structure Validation Handling
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify missing required response fields produces AiServiceMalformedResponseException")
    void testIncompleteStructureResponse() {
        UUID projectId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        ProjectAssessmentRequest request = createSampleRequest(projectId, "MPLADS-2024-VNS-INCOMPLETE");

        // Valid JSON, but assessmentSummary is null
        String incompleteJson = "{\"assessmentSummary\": null, \"engineResults\": null}";

        mockServer.expect(requestTo(ASSESS_ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(incompleteJson, MediaType.APPLICATION_JSON));

        AiServiceMalformedResponseException ex = assertThrows(
                AiServiceMalformedResponseException.class,
                () -> client.assessProject(request, correlationId)
        );

        mockServer.verify();
        assertEquals(correlationId, ex.getCorrelationId());
        assertTrue(ex.getMessage().contains("missing required assessmentSummary"));
    }

    // -------------------------------------------------------------------------
    // 8. Connection Failure Simulation
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify connection refused produces AiServiceConnectionException")
    void testConnectionFailure() {
        UUID projectId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        ProjectAssessmentRequest request = createSampleRequest(projectId, "MPLADS-2024-VNS-CONN");

        // Build a RestClient with a failing request factory simulating connection refused
        ClientHttpRequestFactory failingFactory = new ClientHttpRequestFactory() {
            @Override
            public ClientHttpRequest createRequest(URI uri, HttpMethod httpMethod) throws IOException {
                throw new ResourceAccessException("Connection refused", new ConnectException("Connection refused: connect"));
            }
        };

        RestClient failingRestClient = RestClient.builder()
                .baseUrl("http://unreachable-host:9999")
                .requestFactory(failingFactory)
                .build();

        AiServiceClient failingClient = new AiServiceClient(failingRestClient, "http://unreachable-host:9999", 1000);

        AiServiceConnectionException ex = assertThrows(
                AiServiceConnectionException.class,
                () -> failingClient.assessProject(request, correlationId)
        );

        assertEquals(correlationId, ex.getCorrelationId());
        assertTrue(ex.getMessage().contains("Failed to connect to AI service"));
    }

    // -------------------------------------------------------------------------
    // 9. Timeout Behavior Simulation
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify socket read timeout produces AiServiceTimeoutException")
    void testTimeoutBehavior() {
        UUID projectId = UUID.randomUUID();
        UUID correlationId = UUID.randomUUID();
        ProjectAssessmentRequest request = createSampleRequest(projectId, "MPLADS-2024-VNS-TIMEOUT");

        // Build a RestClient with a failing request factory simulating socket timeout
        ClientHttpRequestFactory timeoutFactory = new ClientHttpRequestFactory() {
            @Override
            public ClientHttpRequest createRequest(URI uri, HttpMethod httpMethod) throws IOException {
                throw new ResourceAccessException("Read timed out", new SocketTimeoutException("Read timed out"));
            }
        };

        RestClient timeoutRestClient = RestClient.builder()
                .baseUrl(BASE_URL)
                .requestFactory(timeoutFactory)
                .build();

        AiServiceClient timeoutClient = new AiServiceClient(timeoutRestClient, BASE_URL, 500);

        AiServiceTimeoutException ex = assertThrows(
                AiServiceTimeoutException.class,
                () -> timeoutClient.assessProject(request, correlationId)
        );

        assertEquals(correlationId, ex.getCorrelationId());
        assertTrue(ex.getMessage().contains("timed out after 500ms"));
    }

    // -------------------------------------------------------------------------
    // 10. Null Request Validation
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify null request throws IllegalArgumentException")
    void testNullRequestThrowsException() {
        assertThrows(IllegalArgumentException.class, () -> client.assessProject(null));
    }
}
