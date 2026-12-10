package com.nirikshan.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.nirikshan.client.dto.*;
import com.nirikshan.config.JwtRoleConverter;
import com.nirikshan.config.RestAccessDeniedHandler;
import com.nirikshan.config.RestAuthenticationEntryPoint;
import com.nirikshan.config.SecurityConfig;
import com.nirikshan.controller.ProjectAssessmentController;
import com.nirikshan.exception.GlobalExceptionHandler;
import com.nirikshan.security.ProjectSecurityService;
import com.nirikshan.service.ProjectAssessmentService;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.test.context.ActiveProfiles;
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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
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
 * End-to-end security integration tests verifying real RSA signature validation,
 * token expiration, tampering detection, and role-based access control.
 *
 * Uses temporary test-generated RSA keys; never commits private keys or static tokens.
 */
@WebMvcTest(controllers = {ProjectAssessmentController.class, JwtAuthenticationIntegrationTest.TestPublicController.class})
@ActiveProfiles("test")
@Import({
        SecurityConfig.class,
        JwtRoleConverter.class,
        RestAuthenticationEntryPoint.class,
        RestAccessDeniedHandler.class,
        GlobalExceptionHandler.class,
        JwtAuthenticationIntegrationTest.TestSecurityConfig.class
})
class JwtAuthenticationIntegrationTest {

    @RestController
    static class TestPublicController {
        @GetMapping("/actuator/health")
        public Map<String, String> health() {
            return Map.of("status", "UP");
        }
    }

    private static KeyPair keyPair;
    private static KeyPair unauthorizedKeyPair;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ProjectAssessmentService projectAssessmentService;

    @MockBean(name = "projectSecurityService")
    private ProjectSecurityService projectSecurityService;

    @BeforeEach
    void setUpSecurityService() {
        when(projectSecurityService.canAssessProject(any(), any())).thenReturn(true);
    }

    @BeforeAll
    static void generateTestRsaKeys() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        unauthorizedKeyPair = generator.generateKeyPair();
    }

    @TestConfiguration
    static class TestSecurityConfig {
        @Bean
        public TestPublicController testPublicController() {
            return new TestPublicController();
        }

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

    private String createSignedJwt(String subject, List<String> roles, Date expiration, KeyPair signerKey) throws Exception {
        return createSignedJwt(subject, roles, expiration, signerKey, "nirikshan-api", "https://auth.example.gov.in");
    }

    private String createSignedJwt(String subject, List<String> roles, Date expiration, KeyPair signerKey, String audience, String issuer) throws Exception {
        JWSSigner signer = new RSASSASigner((RSAPrivateKey) signerKey.getPrivate());
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .subject(subject)
                .audience(audience)
                .issuer(issuer)
                .issueTime(new Date())
                .expirationTime(expiration != null ? expiration : new Date(System.currentTimeMillis() + 3600000));

        if (roles != null) {
            builder.claim("roles", roles);
        }

        SignedJWT signedJWT = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("test-rsa-key").build(),
                builder.build()
        );
        signedJWT.sign(signer);
        return signedJWT.serialize();
    }

    private ProjectAssessmentResponse createSampleResponse(UUID projectId) {
        AssessmentSummary summary = new AssessmentSummary(
                projectId, 50.0, "MODERATE", 1.0, "COMPLETE_EVALUATION", OffsetDateTime.now(), "1.0.0", "Disclaimer"
        );
        EngineResultsCollection engineResults = new EngineResultsCollection(null, null, null, null, null);
        CrossEvidenceTriangulation triangulation = new CrossEvidenceTriangulation(true, true, true, true);
        ExplainabilityReport explainability = new ExplainabilityReport(Collections.emptyList(), Collections.emptyList());
        return new ProjectAssessmentResponse(summary, engineResults, triangulation, explainability);
    }

    // -------------------------------------------------------------------------
    // 1. Missing Token -> HTTP 401
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify request without Bearer token returns HTTP 401 with ApiErrorResponse")
    void test1_NoToken_ReturnsUnauthorized() throws Exception {
        UUID projectId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value(containsString("Authentication required")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 2. Invalid Token -> HTTP 401
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify malformed token format returns HTTP 401")
    void test2_MalformedToken_ReturnsUnauthorized() throws Exception {
        UUID projectId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer not.a.valid.jwt.token")
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 3. Expired Token -> HTTP 401
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify expired RSA-signed token returns HTTP 401")
    void test3_ExpiredToken_ReturnsUnauthorized() throws Exception {
        Date pastDate = new Date(System.currentTimeMillis() - 60000); // 1 minute in the past
        String expiredToken = createSignedJwt("officer-01", List.of("RISK_ANALYST"), pastDate, keyPair);

        UUID projectId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + expiredToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 4. Tampered Signature -> HTTP 401
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify token signed by unknown/untrusted private key returns HTTP 401")
    void test4_TamperedSignature_ReturnsUnauthorized() throws Exception {
        // Signed with unauthorized key pair not trusted by decoder
        String forgedToken = createSignedJwt("officer-attacker", List.of("NIRIKSHAN_ADMIN"), null, unauthorizedKeyPair);

        UUID projectId = UUID.randomUUID();
        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + forgedToken)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 5. Valid RSA Token & Role: NIRIKSHAN_ADMIN -> HTTP 200
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify valid RSA token with role NIRIKSHAN_ADMIN succeeds with HTTP 200")
    void test5_RoleNirikshanAdmin_Allowed() throws Exception {
        UUID projectId = UUID.randomUUID();
        String token = createSignedJwt("admin-user-01", List.of("NIRIKSHAN_ADMIN"), null, keyPair);
        when(projectAssessmentService.assessProject(eq(projectId), any(), any(), eq("admin-user-01"), eq("NIRIKSHAN_ADMIN")))
                .thenReturn(createSampleResponse(projectId));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assessmentSummary.projectId").value(projectId.toString()));

        verify(projectAssessmentService).assessProject(eq(projectId), any(), any(), eq("admin-user-01"), eq("NIRIKSHAN_ADMIN"));
    }

    // -------------------------------------------------------------------------
    // 6. Valid RSA Token & Role: RISK_ANALYST -> HTTP 200
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify valid RSA token with role RISK_ANALYST succeeds with HTTP 200")
    void test6_RoleRiskAnalyst_Allowed() throws Exception {
        UUID projectId = UUID.randomUUID();
        String token = createSignedJwt("analyst-user-02", List.of("RISK_ANALYST"), null, keyPair);
        when(projectAssessmentService.assessProject(eq(projectId), any(), any(), eq("analyst-user-02"), eq("RISK_ANALYST")))
                .thenReturn(createSampleResponse(projectId));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), any(), any(), eq("analyst-user-02"), eq("RISK_ANALYST"));
    }

    // -------------------------------------------------------------------------
    // 7. Valid RSA Token & Role: DISTRICT_REVIEWER -> HTTP 200
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify valid RSA token with role DISTRICT_REVIEWER succeeds with HTTP 200")
    void test7_RoleDistrictReviewer_Allowed() throws Exception {
        UUID projectId = UUID.randomUUID();
        String token = createSignedJwt("reviewer-user-03", List.of("DISTRICT_REVIEWER"), null, keyPair);
        when(projectAssessmentService.assessProject(eq(projectId), any(), any(), eq("reviewer-user-03"), eq("DISTRICT_REVIEWER")))
                .thenReturn(createSampleResponse(projectId));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), any(), any(), eq("reviewer-user-03"), eq("DISTRICT_REVIEWER"));
    }

    // -------------------------------------------------------------------------
    // 8. Valid RSA Token & Role: FIELD_INSPECTOR -> HTTP 403 Forbidden
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify authenticated FIELD_INSPECTOR is denied assessment execution with HTTP 403")
    void test8_RoleFieldInspector_Forbidden() throws Exception {
        UUID projectId = UUID.randomUUID();
        String token = createSignedJwt("inspector-user-04", List.of("FIELD_INSPECTOR"), null, keyPair);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value(containsString("Access denied")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 9. Valid RSA Token & Unknown Role -> HTTP 403 Forbidden
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify authenticated caller with unrecognized role is denied with HTTP 403")
    void test9_RoleUnknown_Forbidden() throws Exception {
        UUID projectId = UUID.randomUUID();
        String token = createSignedJwt("guest-user-05", List.of("GUEST_OBSERVER"), null, keyPair);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 10. Valid RSA Token & Missing Roles Claim -> HTTP 403 Forbidden
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify authenticated caller with missing roles claim is denied with HTTP 403")
    void test10_MissingRolesClaim_Forbidden() throws Exception {
        UUID projectId = UUID.randomUUID();
        String token = createSignedJwt("no-roles-user-06", null, null, keyPair);

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 11. Public Health Endpoint -> HTTP 200 Without Token
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify public actuator health endpoint remains accessible without a token")
    void test11_PublicHealthEndpoint_AccessibleWithoutToken() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    // -------------------------------------------------------------------------
    // 12. Authenticated Subject Attribution Preservation
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify authenticated JWT subject (sub) is correctly extracted and attributed")
    void test12_AuthenticatedSubject_AttributedToAssessment() throws Exception {
        UUID projectId = UUID.randomUUID();
        String expectedSub = "usr_0099aa88-bb77-cc66-dd55-ee44ff332211";
        String token = createSignedJwt(expectedSub, List.of("RISK_ANALYST"), null, keyPair);

        when(projectAssessmentService.assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(), eq(expectedSub), eq("RISK_ANALYST")))
                .thenReturn(createSampleResponse(projectId));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(), eq(expectedSub), eq("RISK_ANALYST"));
    }

    // -------------------------------------------------------------------------
    // 13. SEC-332-03: Audience Mismatch -> HTTP 401 Unauthorized
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify token with mismatched audience returns HTTP 401 Unauthorized")
    void testAudienceMismatch_ReturnsUnauthorized() throws Exception {
        UUID projectId = UUID.randomUUID();
        // Valid signature, unexpired, valid issuer, but invalid audience
        String token = createSignedJwt("aud-mismatch-user", List.of("NIRIKSHAN_ADMIN"), null, keyPair,
                "unauthorized-client-audience", "https://auth.example.gov.in");

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value(containsString("Authentication required")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 14. SEC-332-03: Issuer Mismatch -> HTTP 401 Unauthorized
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify token with mismatched issuer returns HTTP 401 Unauthorized")
    void testIssuerMismatch_ReturnsUnauthorized() throws Exception {
        UUID projectId = UUID.randomUUID();
        // Valid signature, unexpired, valid audience, but untrusted rogue issuer
        String token = createSignedJwt("iss-mismatch-user", List.of("NIRIKSHAN_ADMIN"), null, keyPair,
                "nirikshan-api", "https://rogue-idp.untrusted.org");

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("Unauthorized"))
                .andExpect(jsonPath("$.message").value(containsString("Authentication required")));

        verifyNoInteractions(projectAssessmentService);
    }

    // -------------------------------------------------------------------------
    // 15. SEC-332-01: Multi-Role - FIELD_INSPECTOR before NIRIKSHAN_ADMIN
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify multi-role token with FIELD_INSPECTOR before NIRIKSHAN_ADMIN attributes NIRIKSHAN_ADMIN")
    void testMultiRole_FieldInspectorBeforeNirikshanAdmin_AttributesNirikshanAdmin() throws Exception {
        UUID projectId = UUID.randomUUID();
        String sub = "usr_multi_role_01";
        // FIELD_INSPECTOR appears first in roles list
        String token = createSignedJwt(sub, List.of("FIELD_INSPECTOR", "NIRIKSHAN_ADMIN"), null, keyPair);

        when(projectAssessmentService.assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(), eq(sub), eq("NIRIKSHAN_ADMIN")))
                .thenReturn(createSampleResponse(projectId));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(), eq(sub), eq("NIRIKSHAN_ADMIN"));
    }

    // -------------------------------------------------------------------------
    // 16. SEC-332-01: Multi-Role - DISTRICT_REVIEWER before RISK_ANALYST
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Verify multi-role token with DISTRICT_REVIEWER before RISK_ANALYST attributes higher-priority RISK_ANALYST")
    void testMultiRole_DistrictReviewerBeforeRiskAnalyst_AttributesRiskAnalyst() throws Exception {
        UUID projectId = UUID.randomUUID();
        String sub = "usr_multi_role_02";
        // DISTRICT_REVIEWER appears before RISK_ANALYST
        String token = createSignedJwt(sub, List.of("DISTRICT_REVIEWER", "RISK_ANALYST"), null, keyPair);

        when(projectAssessmentService.assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(), eq(sub), eq("RISK_ANALYST")))
                .thenReturn(createSampleResponse(projectId));

        mockMvc.perform(post("/api/v1/projects/{projectId}/assessments", projectId)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON))
                .andExpect(status().isOk());

        verify(projectAssessmentService).assessProject(eq(projectId), eq("MANUAL_ASSESSMENT"), any(), eq(sub), eq("RISK_ANALYST"));
    }
}
