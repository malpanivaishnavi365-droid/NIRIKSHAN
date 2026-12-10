package com.nirikshan.security;

import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.repository.ProjectGeographicScope;
import com.nirikshan.repository.ProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Isolated unit tests for ProjectSecurityService verifying strict claim parsing,
 * case/whitespace normalization, administrator nationwide access defaults,
 * and fail-closed geographical boundary enforcement.
 */
class ProjectSecurityServiceTest {

    private ProjectRepository projectRepository;
    private UUID projectId;
    private ProjectGeographicScope sampleScope;

    @BeforeEach
    void setUp() {
        projectRepository = mock(ProjectRepository.class);
        projectId = UUID.randomUUID();
        sampleScope = new ProjectGeographicScope(projectId, "Varanasi", "Uttar Pradesh");
        when(projectRepository.findGeographicScopeById(projectId)).thenReturn(Optional.of(sampleScope));
    }

    private Authentication createJwtAuth(String subject, List<String> roles, Map<String, Object> claims) {
        Map<String, Object> allClaims = new LinkedHashMap<>();
        allClaims.put("sub", subject);
        if (roles != null) {
            allClaims.put("roles", roles);
        }
        if (claims != null) {
            allClaims.putAll(claims);
        }

        Jwt jwt = new Jwt(
                "mock-token-value",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "none"),
                allClaims
        );

        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        if (roles != null) {
            roles.forEach(r -> authorities.add(new SimpleGrantedAuthority("ROLE_" + r)));
        }

        return new JwtAuthenticationToken(jwt, authorities, subject);
    }

    // -------------------------------------------------------------------------
    // 1. Administrator Policy Configuration Parsing (Default = false)
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Admin nationwide access defaults to false when null or blank")
    void testAdminDefaultConfiguration_IsFalse() {
        assertFalse(ProjectSecurityService.parseAdminNationwideAccess(null));
        assertFalse(ProjectSecurityService.parseAdminNationwideAccess(""));
        assertFalse(ProjectSecurityService.parseAdminNationwideAccess("   "));

        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", null);
        assertFalse(service.isAdminNationwideAccessEnabled());
    }

    @Test
    @DisplayName("Admin nationwide access is false when explicitly configured as 'false'")
    void testAdminExplicitFalse_IsFalse() {
        assertFalse(ProjectSecurityService.parseAdminNationwideAccess("false"));
        assertFalse(ProjectSecurityService.parseAdminNationwideAccess("FALSE"));

        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        assertFalse(service.isAdminNationwideAccessEnabled());

        Authentication auth = createJwtAuth("admin-1", List.of("NIRIKSHAN_ADMIN"), Collections.emptyMap());
        assertFalse(service.canAssessProject(auth, projectId));
    }

    @Test
    @DisplayName("Admin nationwide access is true only when explicitly configured as 'true'")
    void testAdminExplicitTrue_IsTrue() {
        assertTrue(ProjectSecurityService.parseAdminNationwideAccess("true"));
        assertTrue(ProjectSecurityService.parseAdminNationwideAccess("TRUE"));
        assertTrue(ProjectSecurityService.parseAdminNationwideAccess("  true  "));

        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "true");
        assertTrue(service.isAdminNationwideAccessEnabled());

        Authentication auth = createJwtAuth("admin-1", List.of("NIRIKSHAN_ADMIN"), Collections.emptyMap());
        assertTrue(service.canAssessProject(auth, projectId));
    }

    @ParameterizedTest
    @ValueSource(strings = {"invalid", "maybe", "1", "yes", "enabled", "TRUE_ADMIN", "on"})
    @DisplayName("Invalid configuration values must strictly fail-closed to false")
    void testAdminInvalidConfiguration_StrictlyDefaultsToFalse(String invalidValue) {
        assertFalse(ProjectSecurityService.parseAdminNationwideAccess(invalidValue));

        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", invalidValue);
        assertFalse(service.isAdminNationwideAccessEnabled());

        Authentication auth = createJwtAuth("admin-1", List.of("NIRIKSHAN_ADMIN"), Collections.emptyMap());
        assertFalse(service.canAssessProject(auth, projectId));
    }

    // -------------------------------------------------------------------------
    // 2. Geographical Normalization & Comparison Semantics
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("District and state match case-insensitively with whitespace trimming")
    void testReviewer_CaseInsensitiveAndWhitespace_Allowed() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("rev-1", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "  varanasi  ",
                "state", "  UTTAR PRADESH  "
        ));

        assertTrue(service.canAssessProject(auth, projectId));
    }

    @Test
    @DisplayName("Substring, transliteration or prefix does NOT match (fail-closed)")
    void testReviewer_Substring_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");

        // Substring "Varanas"
        Authentication authSub = createJwtAuth("rev-sub", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanas",
                "state", "Uttar Pradesh"
        ));
        assertFalse(service.canAssessProject(authSub, projectId));

        // Transliteration "Kashi"
        Authentication authKashi = createJwtAuth("rev-kashi", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Kashi",
                "state", "Uttar Pradesh"
        ));
        assertFalse(service.canAssessProject(authKashi, projectId));
    }

    @Test
    @DisplayName("Reviewer with matching district but mismatching state is denied")
    void testReviewer_MismatchingState_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("rev-state-mismatch", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Madhya Pradesh"
        ));

        assertFalse(service.canAssessProject(auth, projectId));
    }

    // -------------------------------------------------------------------------
    // 3. Analyst Scoping & Entitlement
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Analyst with matching state is allowed")
    void testAnalyst_MatchingState_Allowed() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("analyst-1", List.of("RISK_ANALYST"), Map.of(
                "state", "Uttar Pradesh"
        ));

        assertTrue(service.canAssessProject(auth, projectId));
    }

    @Test
    @DisplayName("Analyst with missing state and no nationwide entitlement is denied")
    void testAnalyst_MissingState_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("analyst-no-state", List.of("RISK_ANALYST"), Collections.emptyMap());

        assertFalse(service.canAssessProject(auth, projectId));
    }

    @Test
    @DisplayName("Analyst with explicit nationwide entitlement is allowed regardless of state claim")
    void testAnalyst_ExplicitNationwideEntitlement_Allowed() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");

        // Boolean nationwide_access: true
        Authentication authBool = createJwtAuth("analyst-bool", List.of("RISK_ANALYST"), Map.of(
                "nationwide_access", true
        ));
        assertTrue(service.canAssessProject(authBool, projectId));

        // String nationwide_access: "NATIONWIDE"
        Authentication authStr = createJwtAuth("analyst-str", List.of("RISK_ANALYST"), Map.of(
                "nationwide_access", "NATIONWIDE"
        ));
        assertTrue(service.canAssessProject(authStr, projectId));
    }

    // -------------------------------------------------------------------------
    // 4. Dot-Notation Claim Path & Unsupported Nested Structures
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Dot notation correctly traverses nested map claims")
    void testDotNotationClaimExtraction_Success() {
        ProjectSecurityService service = new ProjectSecurityService(
                projectRepository, "geo.district_name", "geo.state_name", "entitlement.nationwide", "false"
        );

        Authentication auth = createJwtAuth("rev-nested", List.of("DISTRICT_REVIEWER"), Map.of(
                "geo", Map.of(
                        "district_name", "Varanasi",
                        "state_name", "Uttar Pradesh"
                )
        ));

        assertTrue(service.canAssessProject(auth, projectId));
    }

    @Test
    @DisplayName("Unsupported nested structures (arrays, non-maps) strictly fail closed to null")
    void testUnsupportedNestedStructures_StrictlyDenied() {
        ProjectSecurityService service = new ProjectSecurityService(
                projectRepository, "geo.district", "state", "nationwide_access", "false"
        );

        // "geo" is a List, not a Map
        Authentication authList = createJwtAuth("rev-bad-nested", List.of("DISTRICT_REVIEWER"), Map.of(
                "geo", List.of("Varanasi"),
                "state", "Uttar Pradesh"
        ));
        assertFalse(service.canAssessProject(authList, projectId));

        // Dotted path through non-map primitive
        Authentication authPrim = createJwtAuth("rev-bad-prim", List.of("DISTRICT_REVIEWER"), Map.of(
                "geo", "simple-string",
                "state", "Uttar Pradesh"
        ));
        assertFalse(service.canAssessProject(authPrim, projectId));
    }

    // -------------------------------------------------------------------------
    // 5. Conflicting Multiple Roles & Unprivileged Role Lockdown
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Conflicting authorized roles (Reviewer + Analyst) are rejected before project lookup")
    void testConflictingAuthorizedRoles_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("rev-analyst", List.of("DISTRICT_REVIEWER", "RISK_ANALYST"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        assertFalse(service.canAssessProject(auth, projectId));
        verifyNoInteractions(projectRepository);
    }

    @Test
    @DisplayName("Conflicting authorized roles (Admin + Analyst) are rejected before project lookup")
    void testConflictingAuthorizedRoles_AdminAndAnalyst_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "true");
        Authentication auth = createJwtAuth("admin-analyst", List.of("NIRIKSHAN_ADMIN", "RISK_ANALYST"), Map.of(
                "state", "Uttar Pradesh"
        ));

        assertFalse(service.canAssessProject(auth, projectId));
        verifyNoInteractions(projectRepository);
    }

    @Test
    @DisplayName("Conflicting authorized roles (Admin + Reviewer) are rejected before project lookup")
    void testConflictingAuthorizedRoles_AdminAndReviewer_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "true");
        Authentication auth = createJwtAuth("admin-reviewer", List.of("NIRIKSHAN_ADMIN", "DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        assertFalse(service.canAssessProject(auth, projectId));
        verifyNoInteractions(projectRepository);
    }

    @Test
    @DisplayName("Authorized role (Admin) combined with FIELD_INSPECTOR is denied before project lookup")
    void testAuthorizedRoleWithFieldInspector_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "true");
        Authentication auth = createJwtAuth("admin-inspector", List.of("NIRIKSHAN_ADMIN", "FIELD_INSPECTOR"), Collections.emptyMap());

        assertFalse(service.canAssessProject(auth, projectId));
        verifyNoInteractions(projectRepository);
    }

    @Test
    @DisplayName("Authorized role (Analyst) combined with GUEST is denied before project lookup")
    void testAuthorizedRoleWithGuest_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("analyst-guest", List.of("RISK_ANALYST", "GUEST"), Map.of(
                "state", "Uttar Pradesh"
        ));

        assertFalse(service.canAssessProject(auth, projectId));
        verifyNoInteractions(projectRepository);
    }

    @Test
    @DisplayName("Duplicate authorized roles are deduplicated and access is permitted when geography matches")
    void testDuplicateAuthorizedRoles_Deduplicated_Allowed() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("rev-dup", List.of("DISTRICT_REVIEWER", "DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        assertTrue(service.canAssessProject(auth, projectId));
        verify(projectRepository).findGeographicScopeById(projectId);
    }

    @Test
    @DisplayName("Sole FIELD_INSPECTOR role is denied assessment execution before project lookup")
    void testSoleFieldInspector_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("inspector-1", List.of("FIELD_INSPECTOR"), Collections.emptyMap());

        assertFalse(service.canAssessProject(auth, projectId));
        verifyNoInteractions(projectRepository);
    }

    @Test
    @DisplayName("Sole GUEST role is denied assessment execution before project lookup")
    void testSoleGuest_Denied() {
        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("guest-1", List.of("GUEST"), Collections.emptyMap());

        assertFalse(service.canAssessProject(auth, projectId));
        verifyNoInteractions(projectRepository);
    }

    // -------------------------------------------------------------------------
    // 6. Project Not Found & Repository Failure
    // -------------------------------------------------------------------------
    @Test
    @DisplayName("Nonexistent project throws ProjectNotFoundException for authorized reviewer")
    void testProjectNotFound_ThrowsProjectNotFoundException() {
        UUID unknownId = UUID.randomUUID();
        when(projectRepository.findGeographicScopeById(unknownId)).thenReturn(Optional.empty());

        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("rev-valid", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        assertThrows(ProjectNotFoundException.class, () -> service.canAssessProject(auth, unknownId));
    }

    @Test
    @DisplayName("Repository lookup exception fails closed (returns false)")
    void testRepositoryException_FailsClosed() {
        when(projectRepository.findGeographicScopeById(projectId)).thenThrow(new RuntimeException("DB offline"));

        ProjectSecurityService service = new ProjectSecurityService(projectRepository, "district", "state", "nationwide_access", "false");
        Authentication auth = createJwtAuth("rev-valid", List.of("DISTRICT_REVIEWER"), Map.of(
                "district", "Varanasi",
                "state", "Uttar Pradesh"
        ));

        assertFalse(service.canAssessProject(auth, projectId));
    }
}
