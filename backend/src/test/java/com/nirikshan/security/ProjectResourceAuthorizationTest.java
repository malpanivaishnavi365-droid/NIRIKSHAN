package com.nirikshan.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nirikshan.client.dto.*;
import com.nirikshan.client.dto.HistoricalAssessmentResponse;
import com.nirikshan.config.JwtRoleConverter;
import com.nirikshan.config.RestAccessDeniedHandler;
import com.nirikshan.config.RestAuthenticationEntryPoint;
import com.nirikshan.config.SecurityConfig;
import com.nirikshan.controller.ProjectAssessmentController;
import com.nirikshan.exception.GlobalExceptionHandler;
import com.nirikshan.repository.ProjectGeographicScope;
import com.nirikshan.repository.ProjectRepository;
import com.nirikshan.service.ProjectAssessmentService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.*;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Targeted resource-level authorization tests verifying fail-closed geographical boundaries.
 * Tests cover all 18 requirements from Slice 3.8 using synthetic RSA JWT tokens and mocked repository projections.
 */
@WebMvcTest(controllers = ProjectAssessmentController.class)
@ActiveProfiles("test")
@Import({
        SecurityConfig.class,
        JwtRoleConverter.class,
        ProjectSecurityService.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        ProjectResourceAuthorizationTest.TestSecurityConfig.class
})
class ProjectResourceAuthorizationTest {

    private static KeyPair keyPair;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProjectRepository projectRepository;

    @MockBean
    private ProjectAssessmentService projectAssessmentService;

    private UUID projectId;
    private ProjectGeographicScope sampleProjectScope;
    private ProjectAssessmentResponse sampleResponse;

    @BeforeAll
    static void generateRsaKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
    }

    @BeforeEach
    void setUp() {
        projectId = UUID.randomUUID();
        // Canonical project located in Varanasi, Uttar Pradesh
        sampleProjectScope = new ProjectGeographicScope(projectId, "Varanasi", "Uttar Pradesh");

        when(projectRepository.findGeographicScopeById(projectId))
                .thenReturn(Optional.of(sampleProjectScope));

        AssessmentSummary summary = new AssessmentSummary(
                projectId, 45.0, "MODERATE", 0.95, "COMPLETE_EVALUATION", OffsetDateTime.now(), "1.0.0", "Disclaimer"
        );
        sampleResponse = new ProjectAssessmentResponse(
                summary,
                new EngineResultsCollection(null, null, null, null, null),
                new CrossEvidenceTriangulation(true, true, true, true),
                new ExplainabilityReport(Collections.emptyList(), Collections.emptyList())
        );

        when(projectAssessmentService.assessProject(eq(projectId), any(), any(), any(), any()))
                .thenReturn(sampleResponse);

        HistoricalAssessmentResponse sampleHistorical = new HistoricalAssessmentResponse(
                UUID.randomUUID(), projectId, OffsetDateTime.now(), "v1.0.0",
                45.0, "MODERATE", 0.85, "COMPLETE",
                summary, null, null, null
        );
        when(projectAssessmentService.getAssessmentHistory(eq(projectId)))
                .thenReturn(List.of(sampleHistorical));
        when(projectAssessmentService.getLatestAssessment(eq(projectId)))
                .thenReturn(sampleHistorical);
    }

    @TestConfiguration
    static class TestSecurityConfig {
        @Bean
        @Primary
        public JwtDecoder testJwtDecoder() {
            NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey((RSAPublicKey) keyPair.getPublic()).build();
            OAuth2TokenValidator<Jwt> timestampValidator = new JwtTimestampValidator(Duration.ofSeconds(0));
            OAuth2TokenValidator<Jwt> audienceValidator = token -> {
                List<String> aud = token.getAudience();
                if (aud != null && aud.contains("nirikshan-api")) {
                    return OAuth2TokenValidatorResult.success();
                }
                return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Audience required", null));
            };
            OAuth2TokenValidator<Jwt> issuerValidator = new JwtIssuerValidator("https://auth.example.gov.in");
            decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(timestampValidator, audienceValidator, issuerValidator));
            return decoder;
        }
    }

    private String createSignedJwt(String subject, List<String> roles, Map<String, Object> customClaims) throws Exception {
        JWSSigner signer = new RSASSASigner((RSAPrivateKey) keyPair.getPrivate());
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .subject(subject)
                .audience("nirikshan-api")
                .issuer("https://auth.example.gov.in")
                .issueTime(new Date())
                .expirationTime(new Date(System.currentTimeMillis() + 3600000));

        if (roles != null) {
            builder.claim("roles", roles);
        }

        if (customClaims != null) {
            customClaims.forEach(builder::claim);
        }

        SignedJWT signedJWT = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test-rsa-key").build(),
                builder.build()
        );
        signedJWT.sign(signer);
        return signedJWT.serialize();
    }

    // -------------------------------------------------------------------------
    // 1. Reviewer from same district and state is allowed -> HTTP 200
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 1: Reviewer from same district and state is allowed")
    void test1_Reviewer_SameDistrictAndState_Allowed() throws Exception {
        String token = createSignedJwt("rev-varanasi", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assessmentSummary.projectId").value(projectId.toString()));

        verify(projectAssessmentService).assessProject(eq(projectId), any(), any(), eq("rev-varanasi"), eq("DISTRICT_REVIEWER"));
    }

    // -------------------------------------------------------------------------
    // 2. Reviewer from another district is denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 2: Reviewer from another district is denied with HTTP 403")
    void test2_Reviewer_CrossDistrict_Denied() throws Exception {
        String token = createSignedJwt("rev-lucknow", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Lucknow",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.message").value(containsString("Access denied")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 3. Reviewer from another state is denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 3: Reviewer from another state is denied with HTTP 403")
    void test3_Reviewer_CrossState_Denied() throws Exception {
        String token = createSignedJwt("rev-bihar", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Bihar"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 4. Missing district claim is denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 4: Reviewer missing district claim is denied with HTTP 403")
    void test4_Reviewer_MissingDistrictClaim_Denied() throws Exception {
        String token = createSignedJwt("rev-no-district", List.of("DISTRICT_REVIEWER"), Map.of(
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 5. Missing state claim is denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 5: Reviewer missing state claim is denied with HTTP 403")
    void test5_Reviewer_MissingStateClaim_Denied() throws Exception {
        String token = createSignedJwt("rev-no-state", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 6. Blank geographical claim is denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 6: Blank district or state claim is denied with HTTP 403")
    void test6_Reviewer_BlankGeographicalClaim_Denied() throws Exception {
        String token = createSignedJwt("rev-blank", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "   ",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 7. Array or malformed district claim is denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 7: Array or non-string district claim fails closed with HTTP 403")
    void test7_Reviewer_ArrayDistrictClaim_Denied() throws Exception {
        String token = createSignedJwt("rev-array", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", List.of("Varanasi", "Lucknow"),
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 8. Conflicting multiple roles do not accidentally grant wider access -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 8: Conflicting authorized roles (Reviewer + Analyst) rejected with HTTP 403")
    void test8_ConflictingRoles_Rejected() throws Exception {
        String token = createSignedJwt("user-conflict", List.of("DISTRICT_REVIEWER", "RISK_ANALYST"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 8b. Authorized role mixed with FIELD_INSPECTOR rejected -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 8b: Authorized role (NIRIKSHAN_ADMIN) mixed with FIELD_INSPECTOR rejected with HTTP 403")
    void test8b_AdminWithFieldInspector_Denied() throws Exception {
        String token = createSignedJwt("admin-inspector", List.of("NIRIKSHAN_ADMIN", "FIELD_INSPECTOR"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 8c. Authorized role mixed with GUEST rejected -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 8c: Authorized role (RISK_ANALYST) mixed with GUEST rejected with HTTP 403")
    void test8c_AnalystWithGuest_Denied() throws Exception {
        String token = createSignedJwt("analyst-guest", List.of("RISK_ANALYST", "GUEST"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 9. Analyst with matching authorized state is allowed -> HTTP 200
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 9: Analyst with matching authorized state is allowed")
    void test9_Analyst_MatchingState_Allowed() throws Exception {
        String token = createSignedJwt("analyst-up", List.of("RISK_ANALYST"), Map.of(
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assessmentSummary.projectId").value(projectId.toString()));

        verify(projectAssessmentService).assessProject(eq(projectId), any(), any(), eq("analyst-up"), eq("RISK_ANALYST"));
    }

    // -------------------------------------------------------------------------
    // 10. Analyst with mismatching state is denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 10: Analyst with mismatching state is denied with HTTP 403")
    void test10_Analyst_MismatchingState_Denied() throws Exception {
        String token = createSignedJwt("analyst-bihar", List.of("RISK_ANALYST"), Map.of(
                "state", "Bihar"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 11. Analyst without explicit scope is denied -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 11: Analyst without explicit state scope or entitlement fails closed with HTTP 403")
    void test11_Analyst_NoScope_Denied() throws Exception {
        String token = createSignedJwt("analyst-no-scope", List.of("RISK_ANALYST"), Collections.emptyMap());

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 11b. Analyst with explicit nationwide entitlement is allowed -> HTTP 200
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 11b: Analyst with explicit nationwide entitlement is allowed")
    void test11b_Analyst_NationwideEntitlement_Allowed() throws Exception {
        String token = createSignedJwt("analyst-central", List.of("RISK_ANALYST"), Map.of(
                "nationwide_access", true
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), any(), any(), eq("analyst-central"), eq("RISK_ANALYST"));
    }

    // -------------------------------------------------------------------------
    // 12. Admin access follows explicitly approved policy -> HTTP 200
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 12: Admin nationwide access defaults to false and is denied with HTTP 403")
    void test12_Admin_DefaultPolicy_Denied() throws Exception {
        String token = createSignedJwt("admin-user", List.of("NIRIKSHAN_ADMIN"), Collections.emptyMap());

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 13. FIELD_INSPECTOR cannot trigger an assessment -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 13: FIELD_INSPECTOR role is denied assessment execution with HTTP 403")
    void test13_FieldInspector_Denied() throws Exception {
        String token = createSignedJwt("inspector-user", List.of("FIELD_INSPECTOR"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 14. GUEST cannot trigger an assessment -> HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 14: GUEST role is denied assessment execution with HTTP 403")
    void test14_Guest_Denied() throws Exception {
        String token = createSignedJwt("guest-user", List.of("GUEST"), Collections.emptyMap());

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 15. Nonexistent project returns HTTP 404
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 15: Nonexistent project ID returns HTTP 404 with standard ApiErrorResponse")
    void test15_NonexistentProject_Returns404() throws Exception {
        UUID unknownProjectId = UUID.randomUUID();
        when(projectRepository.findGeographicScopeById(unknownProjectId)).thenReturn(Optional.empty());

        String token = createSignedJwt("rev-varanasi", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", unknownProjectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value(containsString("Project not found with ID")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 16. Cross-scope denial does not invoke ProjectAssessmentService
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 16: Cross-scope denial strictly ensures zero invocations of assessment pipeline")
    void test16_CrossScope_ZeroServiceInvocations() throws Exception {
        String token = createSignedJwt("rev-agra", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Agra",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 17. Invalid JWT remains rejected with HTTP 401
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 17: Malformed or unparseable JWT remains rejected with HTTP 401")
    void test17_InvalidJwt_ReturnsUnauthorized() throws Exception {
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer totally.invalid.signature")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 18. Existing authorized assessment request behavior remains unchanged
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 18: Authorized assessment request preserves response headers and correlation ID")
    void test18_AuthorizedAssessment_PreservesHeadersAndBody() throws Exception {
        UUID customCorrelationId = UUID.randomUUID();
        String token = createSignedJwt("rev-varanasi", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .header("X-Correlation-ID", customCorrelationId.toString())
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Correlation-ID", customCorrelationId.toString()))
                .andExpect(jsonPath("$.assessmentSummary.verificationPriorityScore").value(45.0));

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), eq(customCorrelationId), eq("rev-varanasi"), eq("DISTRICT_REVIEWER"));
    }

    // -------------------------------------------------------------------------
    // 19. Repository projection lookup failure fails closed with HTTP 403
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Case 19: Unexpected repository exception fails closed with HTTP 403")
    void test19_RepositoryError_FailsClosed() throws Exception {
        when(projectRepository.findGeographicScopeById(projectId))
                .thenThrow(new RuntimeException("Transient connection issue"));

        String token = createSignedJwt("rev-varanasi", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden());

        verifyNoInteractions(projectAssessmentService);
    }

    // =========================================================================
    // SLICE 3.9: GET Assessment History Resource Authorization
    // =========================================================================

    @Test
    @DisplayName("Slice 3.9 History: Authorized district reviewer receives assessment history")
    void test20_History_AuthorizedDistrictReviewer_Allowed() throws Exception {
        String token = createSignedJwt("rev-varanasi", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].projectId").value(projectId.toString()));

        verify(projectAssessmentService).getAssessmentHistory(projectId);
    }

    @Test
    @DisplayName("Slice 3.9 History: Cross-district reviewer receives HTTP 403")
    void test21_History_CrossDistrict_Denied() throws Exception {
        String token = createSignedJwt("rev-jaunpur", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Jaunpur",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 History: Authorized state analyst receives assessment history")
    void test22_History_AuthorizedStateAnalyst_Allowed() throws Exception {
        String token = createSignedJwt("analyst-up", List.of("RISK_ANALYST"), Map.of(
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());

        verify(projectAssessmentService).getAssessmentHistory(projectId);
    }

    @Test
    @DisplayName("Slice 3.9 History: Cross-state analyst receives HTTP 403")
    void test23_History_CrossState_Denied() throws Exception {
        String token = createSignedJwt("analyst-bihar", List.of("RISK_ANALYST"), Map.of(
                "state", "Bihar"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 History: Admin nationwide disabled receives HTTP 403")
    void test24_History_AdminNationwideDisabled_Denied() throws Exception {
        String token = createSignedJwt("admin-user", List.of("NIRIKSHAN_ADMIN"), null);

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 History: Field inspector receives HTTP 403")
    void test25_History_FieldInspector_Denied() throws Exception {
        String token = createSignedJwt("insp-1", List.of("FIELD_INSPECTOR"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 History: Guest receives HTTP 403")
    void test26_History_Guest_Denied() throws Exception {
        String token = createSignedJwt("guest-1", List.of("GUEST"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 History: Mixed roles (Admin + Inspector) receive HTTP 403")
    void test27_History_MixedRoles_AdminAndInspector_Denied() throws Exception {
        String token = createSignedJwt("admin-insp", List.of("NIRIKSHAN_ADMIN", "FIELD_INSPECTOR"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 History: Conflicting authorized roles (Reviewer + Analyst) receive HTTP 403")
    void test28_History_ConflictingAuthorizedRoles_Denied() throws Exception {
        String token = createSignedJwt("rev-analyst", List.of("DISTRICT_REVIEWER", "RISK_ANALYST"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // =========================================================================
    // SLICE 3.9: GET Latest Assessment Resource Authorization
    // =========================================================================

    @Test
    @DisplayName("Slice 3.9 Latest: Authorized district reviewer receives latest assessment")
    void test29_Latest_AuthorizedDistrictReviewer_Allowed() throws Exception {
        String token = createSignedJwt("rev-varanasi", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(projectId.toString()))
                .andExpect(jsonPath("$.verificationPriorityScore").value(45.0));

        verify(projectAssessmentService).getLatestAssessment(projectId);
    }

    @Test
    @DisplayName("Slice 3.9 Latest: Cross-district reviewer receives HTTP 403")
    void test30_Latest_CrossDistrict_Denied() throws Exception {
        String token = createSignedJwt("rev-jaunpur", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Jaunpur",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 Latest: Cross-state analyst receives HTTP 403")
    void test31_Latest_CrossState_Denied() throws Exception {
        String token = createSignedJwt("analyst-bihar", List.of("RISK_ANALYST"), Map.of(
                "state", "Bihar"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 Latest: Field inspector receives HTTP 403")
    void test32_Latest_FieldInspector_Denied() throws Exception {
        String token = createSignedJwt("insp-1", List.of("FIELD_INSPECTOR"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 Latest: Guest receives HTTP 403")
    void test33_Latest_Guest_Denied() throws Exception {
        String token = createSignedJwt("guest-1", List.of("GUEST"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 Latest: Mixed roles (Analyst + Guest) receive HTTP 403")
    void test34_Latest_MixedRoles_AnalystAndGuest_Denied() throws Exception {
        String token = createSignedJwt("analyst-guest", List.of("RISK_ANALYST", "GUEST"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    @Test
    @DisplayName("Slice 3.9 Latest: Conflicting authorized roles receive HTTP 403")
    void test35_Latest_ConflictingAuthorizedRoles_Denied() throws Exception {
        String token = createSignedJwt("conflict-roles", List.of("DISTRICT_REVIEWER", "RISK_ANALYST"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        mockMvc.perform(get("/api/v1/projects/{projectId}/assessments/latest", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }
}
