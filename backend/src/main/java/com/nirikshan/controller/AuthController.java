package com.nirikshan.controller;

import com.nirikshan.security.ProjectSecurityService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated identity introspection endpoint.
 * Derives role and geographic jurisdiction strictly from the validated server-side JWT.
 */
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final ProjectSecurityService projectSecurityService;

    public AuthController(ProjectSecurityService projectSecurityService) {
        this.projectSecurityService = projectSecurityService;
    }

    public record AuthenticatedIdentityDto(
            String subject,
            String role,
            String state,
            String district,
            boolean nationwideAccess,
            boolean authorized
    ) {}

    @GetMapping("/me")
    public ResponseEntity<AuthenticatedIdentityDto> getCurrentIdentity(Authentication authentication) {
        ProjectSecurityService.UserGeographicScope scope = projectSecurityService.resolveCallerScope(authentication);

        String role = scope.primaryRole();
        if (role == null && authentication != null) {
            role = authentication.getAuthorities().stream()
                    .map(GrantedAuthority::getAuthority)
                    .filter(a -> a != null && a.startsWith("ROLE_"))
                    .findFirst()
                    .orElse(null);
        }

        String state = scope.state();
        String district = scope.district();
        if ("ROLE_FIELD_INSPECTOR".equals(role) && authentication instanceof JwtAuthenticationToken jwtAuth) {
            Jwt jwt = jwtAuth.getToken();
            if (state == null) {
                Object s = jwt.getClaims().get("state");
                if (s instanceof String str && !str.isBlank()) state = str.trim();
            }
            if (district == null) {
                Object d = jwt.getClaims().get("district");
                if (d instanceof String str && !str.isBlank()) district = str.trim();
            }
        }

        String normalizedRole = role != null && role.startsWith("ROLE_") ? role.substring(5) : role;

        return ResponseEntity.ok(new AuthenticatedIdentityDto(
                authentication != null ? authentication.getName() : null,
                normalizedRole,
                state,
                district,
                scope.isNationwide(),
                scope.isAuthorized() || "FIELD_INSPECTOR".equals(normalizedRole)
        ));
    }
}
