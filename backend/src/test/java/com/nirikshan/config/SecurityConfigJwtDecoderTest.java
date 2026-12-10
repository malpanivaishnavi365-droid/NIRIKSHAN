package com.nirikshan.config;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.JWSSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.*;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.util.Date;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Direct production factory verification for {@link SecurityConfig#jwtDecoder(String, String, String, long)}.
 *
 * Verifies that the actual factory method instantiates a properly configured NimbusJwtDecoder
 * with RSA signature verification, audience enforcement, bounded clock skew, and issuer validation.
 *
 * Uses an in-memory JDK HttpServer to serve a test JWKS document locally without external network dependencies.
 */
class SecurityConfigJwtDecoderTest {

    private static KeyPair keyPair;
    private static KeyPair unauthorizedKeyPair;
    private static HttpServer localServer;
    private static String jwksUri;
    private static String serverBaseUrl;

    private final SecurityConfig securityConfig = new SecurityConfig(null, null, null);

    private static final String CONFIGURED_ISSUER = "https://auth.example.gov.in";
    private static final String CONFIGURED_AUDIENCE = "nirikshan-api";
    private static final long CLOCK_SKEW_SECONDS = 60;

    @BeforeAll
    static void startLocalJwksServer() throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        keyPair = generator.generateKeyPair();
        unauthorizedKeyPair = generator.generateKeyPair();

        RSAKey rsaJwk = new RSAKey.Builder((RSAPublicKey) keyPair.getPublic())
                .keyID("prod-factory-key-01")
                .build();
        JWKSet jwkSet = new JWKSet(rsaJwk);
        String jwkResponseJson = jwkSet.toString();

        localServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);

        localServer.createContext("/jwks.json", exchange -> {
            byte[] bytes = jwkResponseJson.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        int port = localServer.getAddress().getPort();
        serverBaseUrl = "http://127.0.0.1:" + port;
        jwksUri = serverBaseUrl + "/jwks.json";

        localServer.createContext("/.well-known/openid-configuration", exchange -> {
            String openIdConfig = "{\"issuer\":\"" + serverBaseUrl + "\",\"jwks_uri\":\"" + jwksUri + "\"}";
            byte[] bytes = openIdConfig.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });

        localServer.start();
    }

    @AfterAll
    static void stopLocalJwksServer() {
        if (localServer != null) {
            localServer.stop(0);
        }
    }

    private String createSignedJwt(String subject, String issuer, String audience, KeyPair signerKey, Date expiration) throws Exception {
        return createSignedJwt(subject, issuer, audience, signerKey, null, null, expiration);
    }

    private String createSignedJwt(String subject, String issuer, String audience, KeyPair signerKey,
                                   Date issueTime, Date notBefore, Date expiration) throws Exception {
        JWSSigner signer = new RSASSASigner((RSAPrivateKey) signerKey.getPrivate());
        JWTClaimsSet.Builder builder = new JWTClaimsSet.Builder()
                .subject(subject)
                .issuer(issuer)
                .audience(audience)
                .claim("roles", List.of("NIRIKSHAN_ADMIN"));

        if (issueTime != null) {
            builder.issueTime(issueTime);
        } else {
            builder.issueTime(new Date());
        }
        if (notBefore != null) {
            builder.notBeforeTime(notBefore);
        }
        if (expiration != null) {
            builder.expirationTime(expiration);
        } else {
            builder.expirationTime(new Date(System.currentTimeMillis() + 3600000));
        }

        SignedJWT signedJWT = new SignedJWT(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("prod-factory-key-01").build(),
                builder.build()
        );
        signedJWT.sign(signer);
        return signedJWT.serialize();
    }

    // =========================================================================
    // Configuration A: JWKS URI + Issuer URI both configured
    // =========================================================================

    @Test
    @DisplayName("Configuration A: Valid token with matching issuer and audience is accepted")
    void testConfigA_ValidTokenAccepted() throws Exception {
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, CLOCK_SKEW_SECONDS);

        String token = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, keyPair, null);
        Jwt decoded = decoder.decode(token);

        assertNotNull(decoded);
        assertEquals("admin-user-01", decoded.getSubject());
        assertEquals(CONFIGURED_ISSUER, decoded.getIssuer().toString());
        assertTrue(decoded.getAudience().contains(CONFIGURED_AUDIENCE));
    }

    @Test
    @DisplayName("Configuration A: Correctly signed token with mismatched issuer is rejected")
    void testConfigA_IssuerMismatchRejected() throws Exception {
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, CLOCK_SKEW_SECONDS);

        String rogueIssuerToken = createSignedJwt("admin-user-01", "https://rogue-idp.untrusted.org", CONFIGURED_AUDIENCE, keyPair, null);

        BadJwtException ex = assertThrows(BadJwtException.class, () -> decoder.decode(rogueIssuerToken));
        assertTrue(ex.getMessage().contains("iss") || ex.getMessage().contains("invalid_token") || ex.getMessage().contains("claims"));
    }

    @Test
    @DisplayName("Configuration A: Correctly signed token with mismatched audience is rejected")
    void testConfigA_AudienceMismatchRejected() throws Exception {
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, CLOCK_SKEW_SECONDS);

        String wrongAudienceToken = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, "wrong-client-aud", keyPair, null);

        BadJwtException ex = assertThrows(BadJwtException.class, () -> decoder.decode(wrongAudienceToken));
        assertTrue(ex.getMessage().contains("audience") || ex.getMessage().contains("invalid_token") || ex.getMessage().contains("claims"));
    }

    @Test
    @DisplayName("Configuration A: Token signed with unauthorized RSA key is rejected")
    void testConfigA_UntrustedSignatureRejected() throws Exception {
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, CLOCK_SKEW_SECONDS);

        String forgedToken = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, unauthorizedKeyPair, null);

        assertThrows(BadJwtException.class, () -> decoder.decode(forgedToken));
    }

    // =========================================================================
    // Configuration B: JWKS URI configured without Issuer URI
    // =========================================================================

    @Test
    @DisplayName("Configuration B: Without configured issuer, valid signature and audience succeed regardless of issuer")
    void testConfigB_JwksOnly_NoIssuerValidation() throws Exception {
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, "", CONFIGURED_AUDIENCE, CLOCK_SKEW_SECONDS);

        String token = createSignedJwt("analyst-02", "https://any-issuer.example.com", CONFIGURED_AUDIENCE, keyPair, null);
        Jwt decoded = decoder.decode(token);

        assertNotNull(decoded);
        assertEquals("analyst-02", decoded.getSubject());
        assertEquals("https://any-issuer.example.com", decoded.getIssuer().toString());
    }

    @Test
    @DisplayName("Configuration B: Without configured issuer, audience is still strictly validated")
    void testConfigB_JwksOnly_AudienceStillEnforced() throws Exception {
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, null, CONFIGURED_AUDIENCE, CLOCK_SKEW_SECONDS);

        String wrongAudienceToken = createSignedJwt("analyst-02", "https://any-issuer.example.com", "wrong-aud", keyPair, null);

        assertThrows(BadJwtException.class, () -> decoder.decode(wrongAudienceToken));
    }

    // =========================================================================
    // Configuration C: Issuer URI configured without explicit JWKS URI (OIDC discovery)
    // =========================================================================

    @Test
    @DisplayName("Configuration C: Issuer-only configuration discovers JWKS via OIDC discovery and validates token")
    void testConfigC_IssuerOnly_OidcDiscovery() throws Exception {
        JwtDecoder decoder = securityConfig.jwtDecoder("", serverBaseUrl, CONFIGURED_AUDIENCE, CLOCK_SKEW_SECONDS);

        String token = createSignedJwt("analyst-03", serverBaseUrl, CONFIGURED_AUDIENCE, keyPair, null);
        Jwt decoded = decoder.decode(token);

        assertNotNull(decoded);
        assertEquals("analyst-03", decoded.getSubject());
        assertEquals(serverBaseUrl, decoded.getIssuer().toString());
    }

    // =========================================================================
    // Configuration D: Neither JWKS URI nor Issuer URI configured (Fail Closed)
    // =========================================================================

    @Test
    @DisplayName("Configuration D: Neither JWKS nor Issuer URI configured fails closed with BadJwtException")
    void testConfigD_UnconfiguredFailsClosed() throws Exception {
        JwtDecoder decoder = securityConfig.jwtDecoder("", "", CONFIGURED_AUDIENCE, CLOCK_SKEW_SECONDS);

        String token = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, keyPair, null);

        BadJwtException ex = assertThrows(BadJwtException.class, () -> decoder.decode(token));
        assertTrue(ex.getMessage().contains("JWT verification is unconfigured"));
    }

    @Test
    @DisplayName("Configuration D: Null parameters also fail closed")
    void testConfigD_NullParametersFailClosed() throws Exception {
        JwtDecoder decoder = securityConfig.jwtDecoder(null, null, CONFIGURED_AUDIENCE, CLOCK_SKEW_SECONDS);

        String token = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, keyPair, null);

        BadJwtException ex = assertThrows(BadJwtException.class, () -> decoder.decode(token));
        assertTrue(ex.getMessage().contains("JWT verification is unconfigured"));
    }

    // =========================================================================
    // Timestamp, Expiration, Not-Before, and Clock-Skew Boundary Tests
    // =========================================================================

    @Test
    @DisplayName("Timestamp Boundary: Expired token outside configured clock-skew window is rejected")
    void testTimestamp_ExpiredTokenOutsideClockSkew_Rejected() throws Exception {
        // Clock skew is 30 seconds; token expired 60 seconds ago
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, 30);

        long now = System.currentTimeMillis();
        Date iat = new Date(now - 120_000); // 2 minutes ago
        Date exp = new Date(now - 60_000);  // 60 seconds ago (outside 30s allowance)

        String expiredToken = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, keyPair, iat, null, exp);

        BadJwtException ex = assertThrows(BadJwtException.class, () -> decoder.decode(expiredToken));
        assertTrue(ex.getMessage().contains("expired") || ex.getMessage().contains("Jwt expired at"));
    }

    @Test
    @DisplayName("Timestamp Boundary: Expired token within configured clock-skew window is accepted")
    void testTimestamp_ExpiredTokenWithinClockSkew_Accepted() throws Exception {
        // Clock skew is 60 seconds; token expired 15 seconds ago
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, 60);

        long now = System.currentTimeMillis();
        Date iat = new Date(now - 120_000); // 2 minutes ago
        Date exp = new Date(now - 15_000);  // 15 seconds ago (within 60s allowance)

        String token = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, keyPair, iat, null, exp);

        Jwt decoded = decoder.decode(token);
        assertNotNull(decoded);
        assertEquals("admin-user-01", decoded.getSubject());
    }

    @Test
    @DisplayName("Timestamp Boundary: Token with not-before (nbf) beyond allowed clock-skew window is rejected")
    void testTimestamp_NotBeforeBeyondClockSkew_Rejected() throws Exception {
        // Clock skew is 30 seconds; nbf is 60 seconds in the future
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, 30);

        long now = System.currentTimeMillis();
        Date iat = new Date(now);
        Date nbf = new Date(now + 60_000); // 60 seconds in future (beyond 30s allowance)
        Date exp = new Date(now + 3600_000);

        String futureToken = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, keyPair, iat, nbf, exp);

        BadJwtException ex = assertThrows(BadJwtException.class, () -> decoder.decode(futureToken));
        assertTrue(ex.getMessage().contains("used before") || ex.getMessage().toLowerCase().contains("before"));
    }

    @Test
    @DisplayName("Timestamp Boundary: Token with not-before (nbf) within allowed clock-skew window is accepted")
    void testTimestamp_NotBeforeWithinClockSkew_Accepted() throws Exception {
        // Clock skew is 60 seconds; nbf is 15 seconds in the future
        JwtDecoder decoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, 60);

        long now = System.currentTimeMillis();
        Date iat = new Date(now);
        Date nbf = new Date(now + 15_000); // 15 seconds in future (within 60s allowance)
        Date exp = new Date(now + 3600_000);

        String token = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, keyPair, iat, nbf, exp);

        Jwt decoded = decoder.decode(token);
        assertNotNull(decoded);
        assertEquals("admin-user-01", decoded.getSubject());
    }

    @Test
    @DisplayName("Timestamp Boundary: Configured clock-skew parameter directly affects validation decision")
    void testTimestamp_ClockSkewPassthrough_AffectsValidation() throws Exception {
        long now = System.currentTimeMillis();
        Date iat = new Date(now - 120_000);
        Date exp = new Date(now - 20_000); // Expired 20 seconds ago

        String token = createSignedJwt("admin-user-01", CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, keyPair, iat, null, exp);

        // With clock skew = 0 seconds: 20-second expired token must be REJECTED
        JwtDecoder strictDecoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, 0);
        assertThrows(BadJwtException.class, () -> strictDecoder.decode(token));

        // With clock skew = 60 seconds: 20-second expired token must be ACCEPTED
        JwtDecoder permissiveDecoder = securityConfig.jwtDecoder(jwksUri, CONFIGURED_ISSUER, CONFIGURED_AUDIENCE, 60);
        Jwt decoded = permissiveDecoder.decode(token);
        assertNotNull(decoded);
        assertEquals("admin-user-01", decoded.getSubject());
    }
}
