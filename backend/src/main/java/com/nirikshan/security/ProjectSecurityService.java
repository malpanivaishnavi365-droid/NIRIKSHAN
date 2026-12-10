package com.nirikshan.security;

import com.nirikshan.exception.ProjectNotFoundException;
import com.nirikshan.repository.ProjectGeographicScope;
import com.nirikshan.repository.ProjectRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Service;

import java.util.*;

/**
 * Enforces fail-closed resource-level geographical authorization for NIRIKSHAN projects.
 *
 * Prevents Cross-District BOLA / IDOR access by verifying that the authenticated caller's
 * trusted JWT claims (district, state, or nationwide entitlements) match the canonical
 * geographical boundaries of the requested project.
 */
@Service("projectSecurityService")
public class ProjectSecurityService {

    private static final Logger log = LoggerFactory.getLogger(ProjectSecurityService.class);

    private static final String ROLE_ADMIN = "ROLE_NIRIKSHAN_ADMIN";
    private static final String ROLE_ANALYST = "ROLE_RISK_ANALYST";
    private static final String ROLE_REVIEWER = "ROLE_DISTRICT_REVIEWER";
    private static final String ROLE_INSPECTOR = "ROLE_FIELD_INSPECTOR";
    private static final String ROLE_GUEST = "ROLE_GUEST";

    private final ProjectRepository projectRepository;
    private final String districtClaimPath;
    private final String stateClaimPath;
    private final String nationwideClaimPath;
    private final boolean adminNationwideAccessEnabled;

    public ProjectSecurityService(
            ProjectRepository projectRepository,
            @Value("${nirikshan.security.jwt.district-claim-path:district}") String districtClaimPath,
            @Value("${nirikshan.security.jwt.state-claim-path:state}") String stateClaimPath,
            @Value("${nirikshan.security.jwt.nationwide-entitlement-claim-path:nationwide_access}") String nationwideClaimPath,
            @Value("${nirikshan.security.authorization.admin-nationwide-access-enabled:false}") String adminNationwideAccessConfig) {
        this.projectRepository = projectRepository;
        this.districtClaimPath = (districtClaimPath != null && !districtClaimPath.isBlank()) ? districtClaimPath.trim() : "district";
        this.stateClaimPath = (stateClaimPath != null && !stateClaimPath.isBlank()) ? stateClaimPath.trim() : "state";
        this.nationwideClaimPath = (nationwideClaimPath != null && !nationwideClaimPath.isBlank()) ? nationwideClaimPath.trim() : "nationwide_access";
        this.adminNationwideAccessEnabled = parseAdminNationwideAccess(adminNationwideAccessConfig);
    }

    public static boolean parseAdminNationwideAccess(String config) {
        if (config == null || config.isBlank()) {
            return false;
        }
        String trimmed = config.trim();
        if ("true".equalsIgnoreCase(trimmed)) {
            return true;
        }
        if (!"false".equalsIgnoreCase(trimmed)) {
            log.warn("Invalid admin-nationwide-access-enabled configuration '{}'; strictly defaulting to false (fail-closed)", trimmed);
        }
        return false;
    }

    public boolean isAdminNationwideAccessEnabled() {
        return this.adminNationwideAccessEnabled;
    }

    /**
     * Represents the caller's resolved geographical authorization scope.
     */
    public record UserGeographicScope(
            boolean isNationwide,
            String state,
            String district,
            String primaryRole,
            boolean isAuthorized
    ) {}

    /**
     * Resolves the caller's authorized geographical boundary for filtering project listings and analytics.
     */
    public UserGeographicScope resolveCallerScope(Authentication authentication) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return new UserGeographicScope(false, null, null, null, false);
        }

        Jwt jwt = extractJwt(authentication);
        if (jwt == null) {
            return new UserGeographicScope(false, null, null, null, false);
        }

        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        if (authorities == null || authorities.isEmpty()) {
            return new UserGeographicScope(false, null, null, null, false);
        }

        boolean isAdmin = hasRole(authorities, ROLE_ADMIN);
        boolean isAnalyst = hasRole(authorities, ROLE_ANALYST);
        boolean isReviewer = hasRole(authorities, ROLE_REVIEWER);
        boolean isInspector = hasRole(authorities, ROLE_INSPECTOR);
        boolean isGuest = hasRole(authorities, ROLE_GUEST);

        if (isInspector || isGuest) {
            return new UserGeographicScope(false, null, null, isInspector ? ROLE_INSPECTOR : ROLE_GUEST, false);
        }

        int authorizedRoleCount = (isAdmin ? 1 : 0) + (isAnalyst ? 1 : 0) + (isReviewer ? 1 : 0);
        if (authorizedRoleCount != 1) {
            return new UserGeographicScope(false, null, null, null, false);
        }

        if (isAdmin) {
            if (!this.adminNationwideAccessEnabled) {
                return new UserGeographicScope(false, null, null, ROLE_ADMIN, false);
            }
            return new UserGeographicScope(true, null, null, ROLE_ADMIN, true);
        }

        if (isAnalyst) {
            boolean hasNationwide = checkNationwideEntitlement(jwt);
            if (hasNationwide) {
                return new UserGeographicScope(true, null, null, ROLE_ANALYST, true);
            }
            String callerState = extractStringClaim(jwt, this.stateClaimPath);
            if (callerState == null || callerState.isBlank()) {
                return new UserGeographicScope(false, null, null, ROLE_ANALYST, false);
            }
            return new UserGeographicScope(false, callerState.trim(), null, ROLE_ANALYST, true);
        }

        if (isReviewer) {
            String callerDistrict = extractStringClaim(jwt, this.districtClaimPath);
            String callerState = extractStringClaim(jwt, this.stateClaimPath);
            if (callerDistrict == null || callerDistrict.isBlank() || callerState == null || callerState.isBlank()) {
                return new UserGeographicScope(false, null, null, ROLE_REVIEWER, false);
            }
            return new UserGeographicScope(false, callerState.trim(), callerDistrict.trim(), ROLE_REVIEWER, true);
        }

        return new UserGeographicScope(false, null, null, null, false);
    }

    /**
     * Evaluates whether the authenticated caller has permission to view or access project dossier details.
     */
    public boolean canAccessProject(Authentication authentication, UUID projectId) {
        return canAssessProject(authentication, projectId);
    }

    /**
     * Evaluates whether the authenticated caller has explicit geographical jurisdiction
     * to trigger or perform an assessment on the specified project.
     *
     * @param authentication The active Spring Security Authentication object
     * @param projectId The UUID of the target project
     * @return true if access is explicitly authorized; false if unauthorized or fail-closed
     * @throws ProjectNotFoundException if the target project does not exist
     */
    public boolean canAssessProject(Authentication authentication, UUID projectId) {
        if (authentication == null || !authentication.isAuthenticated()) {
            log.warn("Resource authorization denied: unauthenticated or null authentication");
            return false;
        }

        if (projectId == null) {
            log.warn("Resource authorization denied: target projectId is null");
            return false;
        }

        Jwt jwt = extractJwt(authentication);
        if (jwt == null) {
            log.warn("Resource authorization denied: principal is not a valid JWT for sub='{}'", authentication.getName());
            return false;
        }

        Collection<? extends GrantedAuthority> authorities = authentication.getAuthorities();
        if (authorities == null || authorities.isEmpty()) {
            log.warn("Resource authorization denied: principal '{}' has no granted authorities", jwt.getSubject());
            return false;
        }

        boolean isAdmin = hasRole(authorities, ROLE_ADMIN);
        boolean isAnalyst = hasRole(authorities, ROLE_ANALYST);
        boolean isReviewer = hasRole(authorities, ROLE_REVIEWER);
        boolean isInspector = hasRole(authorities, ROLE_INSPECTOR);
        boolean isGuest = hasRole(authorities, ROLE_GUEST);

        // Explicitly reject roles that are not permitted to trigger assessments
        if (isInspector || isGuest) {
            log.warn("Resource authorization denied: role {} is not authorized to trigger assessments (sub='{}')",
                    isInspector ? "FIELD_INSPECTOR" : "GUEST", jwt.getSubject());
            return false;
        }

        int authorizedRoleCount = (isAdmin ? 1 : 0) + (isAnalyst ? 1 : 0) + (isReviewer ? 1 : 0);
        if (authorizedRoleCount == 0) {
            log.warn("Resource authorization denied: caller possesses no assessment-authorized role (sub='{}')", jwt.getSubject());
            return false;
        }

        // Reject ambiguous or conflicting multiple authorized roles
        if (authorizedRoleCount > 1) {
            log.warn("Resource authorization denied: token contains conflicting authorized roles (admin={}, analyst={}, reviewer={}) for sub='{}'",
                    isAdmin, isAnalyst, isReviewer, jwt.getSubject());
            return false;
        }

        // Pre-validate required caller geographical claims before database query to avoid existence oracles
        String callerDistrict = null;
        String callerState = null;
        boolean hasNationwideEntitlement = false;

        if (isReviewer) {
            callerDistrict = extractStringClaim(jwt, this.districtClaimPath);
            callerState = extractStringClaim(jwt, this.stateClaimPath);

            if (callerDistrict == null || callerDistrict.isBlank()) {
                log.warn("Resource authorization denied: DISTRICT_REVIEWER missing required district claim '{}' (sub='{}')",
                        this.districtClaimPath, jwt.getSubject());
                return false;
            }
            if (callerState == null || callerState.isBlank()) {
                log.warn("Resource authorization denied: DISTRICT_REVIEWER missing required state claim '{}' (sub='{}')",
                        this.stateClaimPath, jwt.getSubject());
                return false;
            }
        } else if (isAnalyst) {
            hasNationwideEntitlement = checkNationwideEntitlement(jwt);
            if (!hasNationwideEntitlement) {
                callerState = extractStringClaim(jwt, this.stateClaimPath);
                if (callerState == null || callerState.isBlank()) {
                    log.warn("Resource authorization denied: RISK_ANALYST missing required state claim '{}' and lacks nationwide entitlement (sub='{}')",
                            this.stateClaimPath, jwt.getSubject());
                    return false;
                }
            }
        }

        // Retrieve project geographical scope via lightweight projection
        Optional<ProjectGeographicScope> scopeOpt;
        try {
            scopeOpt = projectRepository.findGeographicScopeById(projectId);
        } catch (Exception ex) {
            log.error("Resource authorization lookup failure for projectId={}: {}", projectId, ex.getMessage(), ex);
            return false;
        }

        if (scopeOpt.isEmpty()) {
            log.warn("Project not found during security authorization evaluation for projectId={}", projectId);
            throw new ProjectNotFoundException(projectId);
        }

        ProjectGeographicScope projectScope = scopeOpt.get();
        if (projectScope.district() == null || projectScope.district().isBlank()
                || projectScope.state() == null || projectScope.state().isBlank()) {
            log.warn("Resource authorization denied: target project {} has incomplete geographical data (district='{}', state='{}')",
                    projectId, projectScope.district(), projectScope.state());
            return false;
        }

        // Evaluate geographical matching strictly
        if (isAdmin) {
            if (!this.adminNationwideAccessEnabled) {
                log.warn("Resource authorization denied: NIRIKSHAN_ADMIN nationwide access is disabled by configuration");
                return false;
            }
            log.debug("Authorized admin access granted for projectId={} (sub='{}')", projectId, jwt.getSubject());
            return true;
        }

        if (isAnalyst) {
            if (hasNationwideEntitlement) {
                log.debug("Authorized nationwide analyst access granted for projectId={} (sub='{}')", projectId, jwt.getSubject());
                return true;
            }

            String cleanCallerState = callerState.trim();
            String cleanProjectState = projectScope.state().trim();

            if (cleanCallerState.equalsIgnoreCase(cleanProjectState)) {
                log.debug("Authorized state analyst access granted for projectId={}, state='{}' (sub='{}')",
                        projectId, cleanProjectState, jwt.getSubject());
                return true;
            } else {
                log.warn("Resource authorization denied: RISK_ANALYST state '{}' does not match project state '{}' (sub='{}', projectId={})",
                        cleanCallerState, cleanProjectState, jwt.getSubject(), projectId);
                return false;
            }
        }

        if (isReviewer) {
            String cleanCallerDistrict = callerDistrict.trim();
            String cleanCallerState = callerState.trim();
            String cleanProjectDistrict = projectScope.district().trim();
            String cleanProjectState = projectScope.state().trim();

            boolean districtMatches = cleanCallerDistrict.equalsIgnoreCase(cleanProjectDistrict);
            boolean stateMatches = cleanCallerState.equalsIgnoreCase(cleanProjectState);

            if (districtMatches && stateMatches) {
                log.debug("Authorized district reviewer access granted for projectId={}, district='{}', state='{}' (sub='{}')",
                        projectId, cleanProjectDistrict, cleanProjectState, jwt.getSubject());
                return true;
            } else {
                log.warn("Resource authorization denied: DISTRICT_REVIEWER jurisdiction ({}, {}) does not match project geography ({}, {}) (sub='{}', projectId={})",
                        cleanCallerDistrict, cleanCallerState, cleanProjectDistrict, cleanProjectState, jwt.getSubject(), projectId);
                return false;
            }
        }

        return false;
    }

    private boolean hasRole(Collection<? extends GrantedAuthority> authorities, String roleName) {
        for (GrantedAuthority authority : authorities) {
            if (authority != null && roleName.equalsIgnoreCase(authority.getAuthority())) {
                return true;
            }
        }
        return false;
    }

    private Jwt extractJwt(Authentication authentication) {
        if (authentication instanceof JwtAuthenticationToken jwtToken) {
            return jwtToken.getToken();
        }
        if (authentication.getPrincipal() instanceof Jwt principalJwt) {
            return principalJwt;
        }
        return null;
    }

    private boolean checkNationwideEntitlement(Jwt jwt) {
        Object claimValue = resolveClaimByPath(jwt, this.nationwideClaimPath);
        if (claimValue instanceof Boolean b) {
            return Boolean.TRUE.equals(b);
        }
        if (claimValue instanceof String s) {
            String trimmed = s.trim();
            return "true".equalsIgnoreCase(trimmed) || "NATIONWIDE".equalsIgnoreCase(trimmed) || "ALL".equalsIgnoreCase(trimmed);
        }
        return false;
    }

    /**
     * Extracts a strict non-empty String claim, supporting dot notation for nested claims.
     * Rejects Collections, Maps, numbers, or non-String objects to prevent ambiguous multi-value scopes.
     */
    public static String extractStringClaim(Jwt jwt, String path) {
        if (jwt == null || path == null || path.isBlank()) {
            return null;
        }

        Object current = resolveClaimByPath(jwt, path);
        if (current instanceof String s) {
            String trimmed = s.trim();
            return trimmed.isEmpty() ? null : trimmed;
        }

        // Non-string or collections are rejected as invalid/unsupported scope format
        return null;
    }

    private static Object resolveClaimByPath(Jwt jwt, String path) {
        String[] segments = path.split("\\.");
        Object current = jwt.getClaims();

        for (String segment : segments) {
            String trimmedSegment = segment.trim();
            if (current instanceof Map<?, ?> map) {
                current = map.get(trimmedSegment);
            } else {
                return null;
            }
        }
        return current;
    }
}
