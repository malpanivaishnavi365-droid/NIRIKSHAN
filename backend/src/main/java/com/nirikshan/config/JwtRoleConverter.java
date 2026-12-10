package com.nirikshan.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Converts JWT claims to Spring Security GrantedAuthorities.
 *
 * Supports configurable top-level claim names (e.g. "roles") or nested paths
 * (e.g. "realm_access.roles") using dot notation.
 *
 * Requirements:
 * 1. Reads the configured claim path.
 * 2. Accepts only valid string role values.
 * 3. Normalizes role names safely (uppercase, trimmed, prefixed with "ROLE_").
 * 4. Deduplicates authorities.
 * 5. Ignores malformed, non-string, or absent role claims.
 * 6. Never infers privileged roles from usernames or unrelated claims.
 */
@Component
public class JwtRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

    private static final Logger log = LoggerFactory.getLogger(JwtRoleConverter.class);
    private static final String ROLE_PREFIX = "ROLE_";

    private final String rolesClaimPath;

    public JwtRoleConverter(@Value("${nirikshan.security.jwt.roles-claim-path:roles}") String rolesClaimPath) {
        this.rolesClaimPath = (rolesClaimPath != null && !rolesClaimPath.isBlank()) ? rolesClaimPath.trim() : "roles";
    }

    @Override
    public Collection<GrantedAuthority> convert(Jwt jwt) {
        if (jwt == null) {
            return Collections.emptyList();
        }

        List<String> rawRoles = extractRolesFromClaimPath(jwt, this.rolesClaimPath);
        if (rawRoles == null || rawRoles.isEmpty()) {
            return Collections.emptyList();
        }

        Set<GrantedAuthority> authorities = new LinkedHashSet<>();
        for (String role : rawRoles) {
            if (role != null) {
                String cleanRole = role.trim();
                if (!cleanRole.isEmpty()) {
                    String authorityName = cleanRole.toUpperCase(Locale.ROOT);
                    if (!authorityName.startsWith(ROLE_PREFIX)) {
                        authorityName = ROLE_PREFIX + authorityName;
                    }
                    authorities.add(new SimpleGrantedAuthority(authorityName));
                }
            }
        }

        return Collections.unmodifiableSet(authorities);
    }

    /**
     * Traverses claim hierarchy using dot notation.
     * Safely ignores non-string items or malformed path branches.
     */
    public static List<String> extractRolesFromClaimPath(Jwt jwt, String path) {
        if (jwt == null || path == null || path.isBlank()) {
            return Collections.emptyList();
        }

        String[] segments = path.split("\\.");
        Object current = jwt.getClaims();

        for (String segment : segments) {
            String trimmedSegment = segment.trim();
            if (current instanceof Map<?, ?> map) {
                current = map.get(trimmedSegment);
            } else {
                return Collections.emptyList();
            }
        }

        if (current instanceof Collection<?> col) {
            List<String> result = new ArrayList<>();
            for (Object item : col) {
                if (item instanceof String s) {
                    result.add(s);
                }
            }
            return result;
        }

        if (current instanceof String s) {
            return List.of(s);
        }

        return Collections.emptyList();
    }
}
