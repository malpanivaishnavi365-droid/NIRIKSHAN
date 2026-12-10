package com.nirikshan.config;

import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.*;

/**
 * Isolated local demonstration JWT decoder for offline evaluation with mock identities.
 *
 * STRICT SECURITY CONSTRAINTS:
 * 1. Only loads under the "local-demo" Spring profile.
 * 2. Requires explicit opt-in property: nirikshan.security.mock-jwt-enabled=true.
 * 3. Disabled by default in all configurations.
 * 4. Fails application startup if enabled in "prod", "staging", or "live" environments.
 * 5. Accepts ONLY predefined synthetic demo identities; all arbitrary strings fail closed.
 * 6. Never provides access to live government data.
 */
@Configuration
@Profile("local-demo")
@ConditionalOnProperty(name = "nirikshan.security.mock-jwt-enabled", havingValue = "true", matchIfMissing = false)
public class LocalDemoJwtDecoderConfig {

    private static final Logger log = LoggerFactory.getLogger(LocalDemoJwtDecoderConfig.class);

    private final Environment environment;

    public LocalDemoJwtDecoderConfig(Environment environment) {
        this.environment = environment;
    }

    @PostConstruct
    public void validateSafeEnvironment() {
        List<String> activeProfiles = Arrays.asList(environment.getActiveProfiles());
        for (String profile : activeProfiles) {
            String lower = profile.toLowerCase();
            if (lower.contains("prod") || lower.contains("staging") || lower.contains("live")) {
                throw new IllegalStateException(
                        "FATAL SECURITY VIOLATION: Mock JWT decoding is strictly forbidden in production or staging environments! " +
                        "Active profile '" + profile + "' conflicts with mock-jwt-enabled."
                );
            }
        }
        log.warn("================================================================================");
        log.warn("DEMO MODE ACTIVE: LocalDemoJwtDecoderConfig loaded for local synthetic evaluation.");
        log.warn("Production OAuth2 JWT signature verification is REPLACED with static mock tokens.");
        log.warn("DO NOT RUN THIS IN STAGING OR PRODUCTION ENVIRONMENTS!");
        log.warn("================================================================================");
    }

    private static final Map<String, Map<String, Object>> PRESET_IDENTITIES = Map.of(
            "mock-jwt-admin-nationwide", Map.of(
                    "sub", "usr-admin-01",
                    "roles", List.of("NIRIKSHAN_ADMIN"),
                    "nationwide_access", true,
                    "aud", List.of("nirikshan-api"),
                    "iss", "https://auth.nirikshan.gov.in"
            ),
            "mock-jwt-analyst-up", Map.of(
                    "sub", "usr-analyst-up",
                    "roles", List.of("RISK_ANALYST"),
                    "state", "Uttar Pradesh",
                    "nationwide_access", false,
                    "aud", List.of("nirikshan-api"),
                    "iss", "https://auth.nirikshan.gov.in"
            ),
            "mock-jwt-reviewer-varanasi", Map.of(
                    "sub", "usr-reviewer-varanasi",
                    "roles", List.of("DISTRICT_REVIEWER"),
                    "state", "Uttar Pradesh",
                    "district", "Varanasi",
                    "nationwide_access", false,
                    "aud", List.of("nirikshan-api"),
                    "iss", "https://auth.nirikshan.gov.in"
            ),
            "mock-jwt-reviewer-gorakhpur", Map.of(
                    "sub", "usr-reviewer-gorakhpur",
                    "roles", List.of("DISTRICT_REVIEWER"),
                    "state", "Uttar Pradesh",
                    "district", "Gorakhpur",
                    "nationwide_access", false,
                    "aud", List.of("nirikshan-api"),
                    "iss", "https://auth.nirikshan.gov.in"
            ),
            "mock-jwt-inspector-varanasi", Map.of(
                    "sub", "usr-inspector-varanasi",
                    "roles", List.of("FIELD_INSPECTOR"),
                    "state", "Uttar Pradesh",
                    "district", "Varanasi",
                    "nationwide_access", false,
                    "aud", List.of("nirikshan-api"),
                    "iss", "https://auth.nirikshan.gov.in"
            )
    );

    @Bean
    public JwtDecoder localDemoJwtDecoder() {
        return tokenValue -> {
            if (tokenValue == null || tokenValue.isBlank()) {
                throw new BadJwtException("Token must not be empty");
            }
            Map<String, Object> claims = PRESET_IDENTITIES.get(tokenValue.trim());
            if (claims == null) {
                throw new BadJwtException("Unrecognized mock JWT token: " + tokenValue + ". Only preconfigured demo tokens are accepted.");
            }

            Instant now = Instant.now();
            return new Jwt(
                    tokenValue,
                    now.minusSeconds(60),
                    now.plusSeconds(3600),
                    Map.of("alg", "none", "typ", "JWT"),
                    claims
            );
        };
    }
}
