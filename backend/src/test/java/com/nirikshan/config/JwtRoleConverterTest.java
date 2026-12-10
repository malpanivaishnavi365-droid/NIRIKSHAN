package com.nirikshan.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class JwtRoleConverterTest {

    private final JwtRoleConverter defaultConverter = new JwtRoleConverter("roles");
    private final JwtRoleConverter nestedConverter = new JwtRoleConverter("realm_access.roles");

    private Jwt createJwtWithClaims(Map<String, Object> claims) {
        return new Jwt(
                "mock.token.value",
                Instant.now(),
                Instant.now().plusSeconds(3600),
                Map.of("alg", "none"),
                claims
        );
    }

    @Test
    @DisplayName("Verify top-level 'roles' claim is converted to uppercase ROLE_ authorities")
    void testConvert_TopLevelRoles() {
        Jwt jwt = createJwtWithClaims(Map.of(
                "sub", "user-123",
                "roles", List.of("risk_analyst", "DISTRICT_REVIEWER")
        ));

        Collection<GrantedAuthority> authorities = defaultConverter.convert(jwt);
        List<String> authorityNames = authorities.stream().map(GrantedAuthority::getAuthority).toList();

        assertEquals(2, authorities.size());
        assertTrue(authorityNames.contains("ROLE_RISK_ANALYST"));
        assertTrue(authorityNames.contains("ROLE_DISTRICT_REVIEWER"));
    }

    @Test
    @DisplayName("Verify nested 'realm_access.roles' claim is converted correctly")
    void testConvert_NestedRealmAccessRoles() {
        Jwt jwt = createJwtWithClaims(Map.of(
                "sub", "user-456",
                "realm_access", Map.of("roles", List.of("NIRIKSHAN_ADMIN", "field_inspector"))
        ));

        Collection<GrantedAuthority> authorities = nestedConverter.convert(jwt);
        List<String> authorityNames = authorities.stream().map(GrantedAuthority::getAuthority).toList();

        assertEquals(2, authorities.size());
        assertTrue(authorityNames.contains("ROLE_NIRIKSHAN_ADMIN"));
        assertTrue(authorityNames.contains("ROLE_FIELD_INSPECTOR"));
    }

    @Test
    @DisplayName("Verify roles already prefixed with ROLE_ are not double-prefixed")
    void testConvert_AlreadyPrefixedRole() {
        Jwt jwt = createJwtWithClaims(Map.of(
                "sub", "user-789",
                "roles", List.of("ROLE_NIRIKSHAN_ADMIN")
        ));

        Collection<GrantedAuthority> authorities = defaultConverter.convert(jwt);
        List<String> authorityNames = authorities.stream().map(GrantedAuthority::getAuthority).toList();

        assertEquals(1, authorities.size());
        assertTrue(authorityNames.contains("ROLE_NIRIKSHAN_ADMIN"));
        assertFalse(authorityNames.contains("ROLE_ROLE_NIRIKSHAN_ADMIN"));
    }

    @Test
    @DisplayName("Verify duplicate roles in JWT are deduplicated")
    void testConvert_DuplicateRolesDeduplicated() {
        Jwt jwt = createJwtWithClaims(Map.of(
                "sub", "user-dup",
                "roles", List.of("RISK_ANALYST", "risk_analyst", "  RISK_ANALYST  ")
        ));

        Collection<GrantedAuthority> authorities = defaultConverter.convert(jwt);
        assertEquals(1, authorities.size());
        assertEquals("ROLE_RISK_ANALYST", authorities.iterator().next().getAuthority());
    }

    @Test
    @DisplayName("Verify non-string and malformed role claims are ignored safely")
    void testConvert_MalformedRoleItemsIgnored() {
        Map<String, Object> claims = new HashMap<>();
        claims.put("sub", "user-malformed");
        claims.put("roles", Arrays.asList("VALID_ROLE", 12345, null, Map.of("bad", "item"), ""));

        Jwt jwt = createJwtWithClaims(claims);
        Collection<GrantedAuthority> authorities = defaultConverter.convert(jwt);

        assertEquals(1, authorities.size());
        assertEquals("ROLE_VALID_ROLE", authorities.iterator().next().getAuthority());
    }

    @Test
    @DisplayName("Verify absent or null roles claim returns empty authorities without granting privileges")
    void testConvert_AbsentRolesClaim() {
        Jwt jwt = createJwtWithClaims(Map.of("sub", "user-no-roles"));
        Collection<GrantedAuthority> authorities = defaultConverter.convert(jwt);

        assertNotNull(authorities);
        assertTrue(authorities.isEmpty());
    }

    @Test
    @DisplayName("Verify null JWT returns empty authorities safely")
    void testConvert_NullJwt() {
        Collection<GrantedAuthority> authorities = defaultConverter.convert(null);
        assertNotNull(authorities);
        assertTrue(authorities.isEmpty());
    }
}
