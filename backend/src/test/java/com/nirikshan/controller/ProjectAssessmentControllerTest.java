package com.nirikshan.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nirikshan.client.dto.*;
import com.nirikshan.client.exception.*;
import com.nirikshan.config.JwtRoleConverter;
import com.nirikshan.config.RestAccessDeniedHandler;
import com.nirikshan.config.RestAuthenticationEntryPoint;
import com.nirikshan.config.SecurityConfig;
import com.nirikshan.exception.AssessmentNotFoundException;
import com.nirikshan.exception.GlobalExceptionHandler;
import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.security.ProjectSecurityService;
import com.nirikshan.service.ProjectAssessmentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = ProjectAssessmentController.class)
@ActiveProfiles("test")
@Import({
        SecurityConfig.class,
        JwtRoleConverter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class
})
class ProjectAssessmentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private ProjectAssessmentService projectAssessmentService;

    @MockBean(name = "projectSecurityService")
    private ProjectSecurityService projectSecurityService;

    private UUID projectId;
    private ProjectAssessmentResponse sampleResponse;

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID();
        when(projectSecurityService.canAssessProject(any(), any())).thenReturn(true);

        AssessmentSummary summary = new AssessmentSummary(
                projectId,
                54.25,
                "HIGH",
                0.950,
                "COMPLETE_EVALUATION",
                OffsetDateTime.now(),
                "1.0.0-synthetic-baseline",
                "Synthetic baseline assessment."
        );

        EngineResultsCollection engineResults = new EngineResultsCollection(null, null, null, null, null);

        CrossEvidenceTriangulation triangulation = new CrossEvidenceTriangulation(true, true, true, true);
        ExplainabilityReport explainability = new ExplainabilityReport(
                List.of(new PrimaryRiskDriver("High Spatial Proximity", "+18.3 pts", "Candidate nearby", Collections.emptyList(), List.of("cand-1"), Collections.emptyList())),
                List.of(new SuggestedFieldCheckpoint("Verify boundaries", null))
        );

        sampleResponse = new ProjectAssessmentResponse(summary, engineResults, triangulation, explainability);
    }

    // -------------------------------------------------------------------------
    // 1. Successful Assessment Request with Default Trigger Type
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify valid assessment returns HTTP 200 with typed response and generated correlation ID")
    void testAssessProject_Success_DefaultTriggerType() throws Exception {
        when(projectAssessmentService.assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), any(), any()))
                .thenReturn(sampleResponse);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(header().exists("X-Correlation-ID"))
                .andExpect(jsonPath("$.assessmentSummary.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.assessmentSummary.verificationPriorityScore").value(54.25))
                .andExpect(jsonPath("$.assessmentSummary.priorityLevel").value("HIGH"))
                .andExpect(jsonPath("$.assessmentSummary.dataCompletenessIndex").value(0.950))
                .andExpect(jsonPath("$.assessmentSummary.completenessStatus").value("COMPLETE_EVALUATION"))
                .andExpect(jsonPath("$.assessmentSummary.modelVersion").value("1.0.0-synthetic-baseline"))
                .andExpect(jsonPath("$.crossEvidenceTriangulation.isMbExpenditureSynchronized").value(true))
                .andExpect(jsonPath("$.explainability.primaryRiskDrivers[0].factor").value("High Spatial Proximity"));

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("officer"), eq("RISK_ANALYST"));
    }

    // -------------------------------------------------------------------------
    // 2. Successful Assessment with Explicit Trigger Type and Correlation ID in Body
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify valid assessment with custom triggerType and correlationId in body")
    void testAssessProject_Success_ExplicitTriggerTypeAndCorrelationIdInBody() throws Exception {
        UUID customCorrelationId = UUID.randomUUID();
        AssessmentTriggerRequest body = new AssessmentTriggerRequest("TRIGGER_BILL", customCorrelationId);

        when(projectAssessmentService.assessProject(eq(projectId), eq("TRIGGER_BILL"), eq(customCorrelationId), any(), any()))
                .thenReturn(sampleResponse);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", customCorrelationId.toString()))
                .andExpect(jsonPath("$.assessmentSummary.verificationPriorityScore").value(54.25));

        verify(projectAssessmentService).assessProject(eq(projectId), eq("TRIGGER_BILL"), eq(customCorrelationId), eq("officer"), eq("RISK_ANALYST"));
    }

    // -------------------------------------------------------------------------
    // 3. Correlation ID in Header Takes Precedence
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify X-Correlation-ID header takes precedence over request body correlationId")
    void testAssessProject_HeaderCorrelationIdTakesPrecedence() throws Exception {
        UUID headerCorrelationId = UUID.randomUUID();
        UUID bodyCorrelationId = UUID.randomUUID();
        AssessmentTriggerRequest body = new AssessmentTriggerRequest("SWEEP", bodyCorrelationId);

        when(projectAssessmentService.assessProject(eq(projectId), eq("SWEEP"), eq(headerCorrelationId), any(), any()))
                .thenReturn(sampleResponse);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("X-Correlation-ID", headerCorrelationId.toString())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", headerCorrelationId.toString()));

        verify(projectAssessmentService).assessProject(eq(projectId), eq("SWEEP"), eq(headerCorrelationId), eq("officer"), eq("RISK_ANALYST"));
    }

    // -------------------------------------------------------------------------
    // 4. Invalid UUID Format in Path
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify invalid UUID in path returns HTTP 400 Bad Request")
    void testAssessProject_InvalidUuidInPath_ReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/projects/not-a-valid-uuid/assessments")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(containsString("Invalid project UUID format")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 5. Invalid Correlation ID Header
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify malformed X-Correlation-ID header returns HTTP 400 Bad Request")
    void testAssessProject_InvalidCorrelationIdHeader_ReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("X-Correlation-ID", "malformed-corr-id")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value(containsString("Invalid X-Correlation-ID header format")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 6. Invalid Request Body (Malformed JSON)
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify malformed JSON payload returns HTTP 400 Bad Request")
    void testAssessProject_MalformedJson_ReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{invalid-json-body"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("Bad Request"))
                .andExpect(jsonPath("$.message").value("Malformed or invalid request body"));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 7. Project Not Found
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify ProjectNotFoundException returns HTTP 404 Not Found")
    void testAssessProject_ProjectNotFound_ReturnsNotFound() throws Exception {
        when(projectAssessmentService.assessProject(eq(projectId), anyString(), any(UUID.class), any(), any()))
                .thenThrow(new ProjectNotFoundException(projectId));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Project not found with ID: " + projectId));

        verify(projectAssessmentService).assessProject(eq(projectId), anyString(), any(UUID.class), any(), any());
    }

    // -------------------------------------------------------------------------
    // 8. AI Service Unavailable (Connection Failure)
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify AI connection failure returns HTTP 503 Service Unavailable")
    void testAssessProject_AiServiceUnavailable_ReturnsServiceUnavailable() throws Exception {
        UUID corrId = UUID.randomUUID();
        when(projectAssessmentService.assessProject(eq(projectId), anyString(), any(UUID.class), any(), any()))
                .thenThrow(new AiServiceConnectionException("Connection refused", corrId, new ConnectException("Connection refused")));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("X-Correlation-ID", corrId.toString())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("Service Unavailable"))
                .andExpect(jsonPath("$.message").value(containsString("currently unreachable")))
                .andExpect(jsonPath("$.correlationId").value(corrId.toString()));
    }

    // -------------------------------------------------------------------------
    // 9. AI Service Timeout
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify AI service timeout returns HTTP 503 Service Unavailable")
    void testAssessProject_AiServiceTimeout_ReturnsServiceUnavailable() throws Exception {
        UUID corrId = UUID.randomUUID();
        when(projectAssessmentService.assessProject(eq(projectId), anyString(), any(UUID.class), any(), any()))
                .thenThrow(new AiServiceTimeoutException("Read timed out after 5000ms", corrId, new SocketTimeoutException("timeout")));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("X-Correlation-ID", corrId.toString())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("Service Unavailable"))
                .andExpect(jsonPath("$.message").value(containsString("timed out while evaluating project evidence")))
                .andExpect(jsonPath("$.correlationId").value(corrId.toString()));
    }

    // -------------------------------------------------------------------------
    // 10. AI Service Malformed / Bad Response
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify AI service malformed response returns HTTP 502 Bad Gateway")
    void testAssessProject_AiServiceMalformedResponse_ReturnsBadGateway() throws Exception {
        UUID corrId = UUID.randomUUID();
        when(projectAssessmentService.assessProject(eq(projectId), anyString(), any(UUID.class), any(), any()))
                .thenThrow(new AiServiceMalformedResponseException("JSON extract failed", corrId, null));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("X-Correlation-ID", corrId.toString())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.error").value("Bad Gateway"))
                .andExpect(jsonPath("$.message").value(containsString("invalid or failed response")))
                .andExpect(jsonPath("$.correlationId").value(corrId.toString()));
    }

    // -------------------------------------------------------------------------
    // 11. Unexpected Server Error (No Internal Stack Trace Leaked)
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "officer", roles = {"RISK_ANALYST"})
    @DisplayName("Verify unexpected runtime error returns HTTP 500 without leaking stack traces or internal details")
    void testAssessProject_UnexpectedServerError_ReturnsSafeGenericMessage() throws Exception {
        when(projectAssessmentService.assessProject(eq(projectId), anyString(), any(UUID.class), any(), any()))
                .thenThrow(new RuntimeException("FATAL: connection dead to host 10.0.0.1; password=secretCredentials"));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("Internal Server Error"))
                .andExpect(jsonPath("$.message").value("An unexpected internal server error occurred."));
    }

    // -------------------------------------------------------------------------
    // 12. Security Requirement: Unauthenticated Request -> HTTP 401
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify unauthenticated request is rejected with HTTP 401 Unauthorized")
    void testAssessProject_UnauthenticatedRequest_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value(containsString("Authentication required")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 13. Role-Based Access Control: FIELD_INSPECTOR -> HTTP 403 Forbidden
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "inspector", roles = {"FIELD_INSPECTOR"})
    @DisplayName("Verify FIELD_INSPECTOR role is denied assessment execution with HTTP 403 Forbidden")
    void testAssessProject_FieldInspectorRole_ReturnsForbidden() throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value(containsString("Access denied")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 14. Role-Based Access Control: NIRIKSHAN_ADMIN -> HTTP 200 OK
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "admin", roles = {"NIRIKSHAN_ADMIN"})
    @DisplayName("Verify NIRIKSHAN_ADMIN role is permitted to execute assessment")
    void testAssessProject_NirikshanAdminRole_Allowed() throws Exception {
        when(projectAssessmentService.assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("admin"), eq("NIRIKSHAN_ADMIN")))
                .thenReturn(sampleResponse);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("admin"), eq("NIRIKSHAN_ADMIN"));
    }

    // -------------------------------------------------------------------------
    // 15. Role-Based Access Control: DISTRICT_REVIEWER -> HTTP 200 OK
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "reviewer", roles = {"DISTRICT_REVIEWER"})
    @DisplayName("Verify DISTRICT_REVIEWER role is permitted to execute assessment")
    void testAssessProject_DistrictReviewerRole_Allowed() throws Exception {
        when(projectAssessmentService.assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("reviewer"), eq("DISTRICT_REVIEWER")))
                .thenReturn(sampleResponse);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("reviewer"), eq("DISTRICT_REVIEWER"));
    }

    // -------------------------------------------------------------------------
    // 16. SEC-332-01: Multi-Role Attribution - NIRIKSHAN_ADMIN priority over RISK_ANALYST
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "multi-admin", roles = {"RISK_ANALYST", "NIRIKSHAN_ADMIN"})
    @DisplayName("Verify NIRIKSHAN_ADMIN takes deterministic priority over RISK_ANALYST regardless of authority order")
    void testAssessProject_MultipleAuthorizedRoles_NirikshanAdminPriority() throws Exception {
        when(projectAssessmentService.assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("multi-admin"), eq("NIRIKSHAN_ADMIN")))
                .thenReturn(sampleResponse);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("multi-admin"), eq("NIRIKSHAN_ADMIN"));
    }

    // -------------------------------------------------------------------------
    // 17. SEC-332-01: Multi-Role Attribution - RISK_ANALYST priority over DISTRICT_REVIEWER
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "multi-analyst", roles = {"DISTRICT_REVIEWER", "RISK_ANALYST"})
    @DisplayName("Verify RISK_ANALYST takes deterministic priority over DISTRICT_REVIEWER regardless of authority order")
    void testAssessProject_MultipleAuthorizedRoles_RiskAnalystPriority() throws Exception {
        when(projectAssessmentService.assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("multi-analyst"), eq("RISK_ANALYST")))
                .thenReturn(sampleResponse);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("multi-analyst"), eq("RISK_ANALYST"));
    }

    // -------------------------------------------------------------------------
    // 18. SEC-332-01: Multi-Role Attribution - FIELD_INSPECTOR before NIRIKSHAN_ADMIN
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "multi-inspector-admin", roles = {"FIELD_INSPECTOR", "NIRIKSHAN_ADMIN"})
    @DisplayName("Verify FIELD_INSPECTOR appearing before NIRIKSHAN_ADMIN does NOT result in FIELD_INSPECTOR attribution")
    void testAssessProject_FieldInspectorBeforeNirikshanAdmin_AttributesNirikshanAdmin() throws Exception {
        when(projectAssessmentService.assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("multi-inspector-admin"), eq("NIRIKSHAN_ADMIN")))
                .thenReturn(sampleResponse);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(UUID.class), eq("multi-inspector-admin"), eq("NIRIKSHAN_ADMIN"));
    }

    // -------------------------------------------------------------------------
    // 19. SEC-332-01: Unrecognized Role -> HTTP 403 Forbidden
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "guest", roles = {"GUEST_OBSERVER"})
    @DisplayName("Verify unrecognized role is rejected with HTTP 403 Forbidden")
    void testAssessProject_UnrecognizedRole_ReturnsForbidden() throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 20. GET /api/v1/projects/{projectId}/assessments - Success
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "analyst", roles = {"RISK_ANALYST"})
    @DisplayName("Verify GET assessments returns HTTP 200 with historical assessment collection")
    void testGetAssessmentHistory_Success() throws Exception {
        UUID assessmentId1 = UUID.randomUUID();
        UUID assessmentId2 = UUID.randomUUID();

        HistoricalAssessmentResponse h1 = new HistoricalAssessmentResponse(
                assessmentId1, projectId, OffsetDateTime.now().minusDays(1), "v1.0.0",
                75.50, "HIGH", 0.92, "COMPLETE",
                new AssessmentSummary(projectId, 75.50, "HIGH", 0.92, "COMPLETE", OffsetDateTime.now().minusDays(1), "v1.0.0", null),
                null, null, null
        );
        HistoricalAssessmentResponse h2 = new HistoricalAssessmentResponse(
                assessmentId2, projectId, OffsetDateTime.now().minusDays(5), "v1.0.0",
                42.00, "MODERATE", 0.85, "COMPLETE",
                new AssessmentSummary(projectId, 42.00, "MODERATE", 0.85, "COMPLETE", OffsetDateTime.now().minusDays(5), "v1.0.0", null),
                null, null, null
        );

        when(projectAssessmentService.getAssessmentHistory(projectId)).thenReturn(List.of(h1, h2));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(assessmentId1.toString()))
                .andExpect(jsonPath("$[0].assessmentId").value(assessmentId1.toString()))
                .andExpect(jsonPath("$[0].verificationPriorityScore").value(75.50))
                .andExpect(jsonPath("$[0].priorityLevel").value("HIGH"))
                .andExpect(jsonPath("$[1].id").value(assessmentId2.toString()))
                .andExpect(jsonPath("$[1].verificationPriorityScore").value(42.00));

        verify(projectAssessmentService).getAssessmentHistory(projectId);
    }

    // -------------------------------------------------------------------------
    // 21. GET /api/v1/projects/{projectId}/assessments - Empty Collection
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "analyst", roles = {"RISK_ANALYST"})
    @DisplayName("Verify GET assessments for project with no assessments returns HTTP 200 empty array")
    void testGetAssessmentHistory_Empty() throws Exception {
        when(projectAssessmentService.getAssessmentHistory(projectId)).thenReturn(Collections.emptyList());

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));

        verify(projectAssessmentService).getAssessmentHistory(projectId);
    }

    // -------------------------------------------------------------------------
    // 22. GET /api/v1/projects/{projectId}/assessments - Malformed UUID
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "analyst", roles = {"RISK_ANALYST"})
    @DisplayName("Verify GET assessments with malformed UUID returns HTTP 400 Bad Request")
    void testGetAssessmentHistory_MalformedUuid_ReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", "invalid-uuid-format")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("Invalid project UUID format")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 23. GET /api/v1/projects/{projectId}/assessments - Access Denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "reviewer", roles = {"DISTRICT_REVIEWER"})
    @DisplayName("Verify GET assessments denied by resource security returns HTTP 403")
    void testGetAssessmentHistory_AccessDenied_ReturnsForbidden() throws Exception {
        when(projectSecurityService.canAssessProject(any(), eq(projectId))).thenReturn(false);

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 24. GET /api/v1/projects/{projectId}/assessments/latest - Success with Data Serialization
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "analyst", roles = {"RISK_ANALYST"})
    @DisplayName("Verify GET latest assessment returns HTTP 200 with full 5-engine evaluation and null scores preserved")
    void testGetLatestAssessment_Success() throws Exception {
        UUID assessmentId = UUID.randomUUID();

        CostAnomalyEngineResult cost = new CostAnomalyEngineResult(
                "EVALUATED", 45.2, 0.85, "High confidence", null,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                "COST_ANOMALY", "UNIT_COST", "Rate outlier", Map.of("deviation", 25), "DSR", "Verify on-site",
                Collections.emptyList()
        );

        DuplicateDetectionEngineResult dup = new DuplicateDetectionEngineResult(
                "EVALUATED", 85.0, 0.90, "Duplicate spatial proximity", null,
                Collections.emptyList(), List.of("cand-1"), Collections.emptyList(),
                "DUPLICATE_DETECTION", "SPATIAL_OVERLAP", "Potential overlap",
                4, 85.0, 32.5,
                Map.of("proximityMeters", 32.5), "GEO_BUFFER", "Inspect boundaries",
                Collections.emptyList()
        );

        DelayPredictionEngineResult delay = new DelayPredictionEngineResult(
                "INSUFFICIENT_DATA", null, 0.40, "Missing dates", "Milestone 2 not recorded",
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                "DELAY_PREDICTION", "MILESTONE_LAG", "Timeline incomplete",
                Collections.emptyMap(), "SCHEDULE", "Request agency timeline",
                Collections.emptyList()
        );

        ProgressExpenditureEngineResult prog = new ProgressExpenditureEngineResult(
                "EVALUATED", 25.0, 0.88, "Progress spend aligned", null,
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                "PROGRESS_EXPENDITURE", "SPEND_MATCH", "Aligned",
                0.05, Map.of("expenditurePct", 75.0), "BILL_TO_MB", "Routine check",
                Collections.emptyList()
        );

        VisualEvidenceEngineResult vis = new VisualEvidenceEngineResult(
                "FAILED", null, null, "Photo EXIF invalid", "Cannot extract GPS",
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(),
                "VISUAL_EVIDENCE", "EXIF_ERROR", "Metadata corrupt",
                null, null, null, null,
                Collections.emptyMap(), "PHOTO_ANALYSIS", "Retake site photos",
                Collections.emptyList()
        );

        EngineResultsCollection engines = new EngineResultsCollection(cost, dup, delay, prog, vis);
        CrossEvidenceTriangulation tri = new CrossEvidenceTriangulation(true, true, true, false, true, true, false, null);
        ExplainabilityReport explain = new ExplainabilityReport(
                List.of(new PrimaryRiskDriver("High Overlap", "+35 pts", "Close candidate", Collections.emptyList(), List.of("cand-1"), Collections.emptyList())),
                List.of(new SuggestedFieldCheckpoint("Check road boundary", null))
        );

        HistoricalAssessmentResponse latest = new HistoricalAssessmentResponse(
                assessmentId, projectId, OffsetDateTime.now(), "v1.2.0",
                68.50, "HIGH", 0.91, "COMPLETE_EVALUATION",
                new AssessmentSummary(projectId, 68.50, "HIGH", 0.91, "COMPLETE_EVALUATION", OffsetDateTime.now(), "v1.2.0", "Disclaimer"),
                engines, tri, explain
        );

        when(projectAssessmentService.getLatestAssessment(projectId)).thenReturn(latest);

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(assessmentId.toString()))
                .andExpect(jsonPath("$.assessmentId").value(assessmentId.toString()))
                .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.verificationPriorityScore").value(68.50))
                .andExpect(jsonPath("$.priorityLevel").value("HIGH"))
                .andExpect(jsonPath("$.dataCompletenessIndex").value(0.91))
                // Engine results
                .andExpect(jsonPath("$.engineResults.costAnomaly.status").value("EVALUATED"))
                .andExpect(jsonPath("$.engineResults.costAnomaly.score").value(45.2))
                .andExpect(jsonPath("$.engineResults.duplicateRisk.status").value("EVALUATED"))
                .andExpect(jsonPath("$.engineResults.duplicateRisk.screenedCandidatesCount").value(4))
                // Null score preserved for delay
                .andExpect(jsonPath("$.engineResults.delayRisk.status").value("INSUFFICIENT_DATA"))
                .andExpect(jsonPath("$.engineResults.delayRisk.score").doesNotExist())
                // Progress spend
                .andExpect(jsonPath("$.engineResults.progressSpendDivergence.status").value("EVALUATED"))
                .andExpect(jsonPath("$.engineResults.progressSpendDivergence.divergenceIndex").value(0.05))
                // Failed status and null score preserved for visual evidence
                .andExpect(jsonPath("$.engineResults.visualEvidence.status").value("FAILED"))
                .andExpect(jsonPath("$.engineResults.visualEvidence.score").doesNotExist())
                // Cross evidence triangulation
                .andExpect(jsonPath("$.crossEvidenceTriangulation.isMbExpenditureSynchronized").value(true))
                .andExpect(jsonPath("$.crossEvidenceTriangulation.duplicateSpatialFound").value(false))
                // Explainability
                .andExpect(jsonPath("$.explainability.primaryRiskDrivers[0].factor").value("High Overlap"));

        verify(projectAssessmentService).getLatestAssessment(projectId);
    }

    // -------------------------------------------------------------------------
    // 25. GET /api/v1/projects/{projectId}/assessments/latest - No Assessment -> HTTP 404
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "analyst", roles = {"RISK_ANALYST"})
    @DisplayName("Verify GET latest assessment when project exists but has no assessment returns HTTP 404")
    void testGetLatestAssessment_NoAssessment_ReturnsNotFound() throws Exception {
        when(projectAssessmentService.getLatestAssessment(projectId))
                .thenThrow(new AssessmentNotFoundException(projectId));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value(containsString("No assessment found for project ID")));

        verify(projectAssessmentService).getLatestAssessment(projectId);
    }

    // -------------------------------------------------------------------------
    // 26. GET /api/v1/projects/{projectId}/assessments/latest - Malformed UUID
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "analyst", roles = {"RISK_ANALYST"})
    @DisplayName("Verify GET latest assessment with malformed UUID returns HTTP 400 Bad Request")
    void testGetLatestAssessment_MalformedUuid_ReturnsBadRequest() throws Exception {
        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", "invalid-uuid")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value(containsString("Invalid project UUID format")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 27. GET /api/v1/projects/{projectId}/assessments/latest - Access Denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "reviewer", roles = {"DISTRICT_REVIEWER"})
    @DisplayName("Verify GET latest assessment denied by resource security returns HTTP 403")
    void testGetLatestAssessment_AccessDenied_ReturnsForbidden() throws Exception {
        when(projectSecurityService.canAssessProject(any(), eq(projectId))).thenReturn(false);

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 28. GET /api/v1/projects/{projectId}/assessments/latest - Project Not Found -> HTTP 404
    // -------------------------------------------------------------------------
    @Test
    @WithMockUser(username = "analyst", roles = {"RISK_ANALYST"})
    @DisplayName("Verify GET latest assessment when project does not exist returns HTTP 404")
    void testGetLatestAssessment_ProjectNotFound_ReturnsNotFound() throws Exception {
        when(projectSecurityService.canAssessProject(any(), eq(projectId)))
                .thenThrow(new ProjectNotFoundException(projectId));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(containsString("Project not found with ID")));

        verifyNoInteractions(projectAssessmentService);
    }
}
