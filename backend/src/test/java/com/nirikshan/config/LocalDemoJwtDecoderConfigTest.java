package com.nirikshan.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.env.Environment;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class LocalDemoJwtDecoderConfigTest {

    @Test
    @DisplayName("Local decoder successfully decodes valid preset demo tokens")
    void testValidPresetTokens() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("local-demo");
        LocalDemoJwtDecoderConfig config = new LocalDemoJwtDecoderConfig(env);
        config.validateSafeEnvironment();

        JwtDecoder decoder = config.localDemoJwtDecoder();

        Jwt adminJwt = decoder.decode("mock-jwt-admin-nationwide");
        assertThat(adminJwt.getSubject()).isEqualTo("usr-admin-01");
        assertThat(adminJwt.getClaimAsStringList("roles")).containsExactly("NIRIKSHAN_ADMIN");
        assertThat(adminJwt.getClaimAsBoolean("nationwide_access")).isTrue();

        Jwt reviewerJwt = decoder.decode("mock-jwt-reviewer-varanasi");
        assertThat(reviewerJwt.getSubject()).isEqualTo("usr-reviewer-varanasi");
        assertThat(reviewerJwt.getClaimAsString("district")).isEqualTo("Varanasi");
        assertThat(reviewerJwt.getClaimAsString("state")).isEqualTo("Uttar Pradesh");
    }

    @Test
    @DisplayName("Local decoder strictly rejects arbitrary mock tokens")
    void testArbitraryTokenRejected() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("local-demo");
        LocalDemoJwtDecoderConfig config = new LocalDemoJwtDecoderConfig(env);
        JwtDecoder decoder = config.localDemoJwtDecoder();

        assertThatThrownBy(() -> decoder.decode("mock-jwt-hacker-admin"))
                .isInstanceOf(BadJwtException.class)
                .hasMessageContaining("Unrecognized mock JWT token");

        assertThatThrownBy(() -> decoder.decode(""))
                .isInstanceOf(BadJwtException.class);
    }

    @Test
    @DisplayName("Startup validation fails fast if prod or staging profile is active")
    void testStartupValidationFailsInProdOrStaging() {
        MockEnvironment prodEnv = new MockEnvironment();
        prodEnv.setActiveProfiles("prod", "local-demo");
        LocalDemoJwtDecoderConfig prodConfig = new LocalDemoJwtDecoderConfig(prodEnv);

        assertThatThrownBy(prodConfig::validateSafeEnvironment)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FATAL SECURITY VIOLATION");

        MockEnvironment stagingEnv = new MockEnvironment();
        stagingEnv.setActiveProfiles("staging");
        LocalDemoJwtDecoderConfig stagingConfig = new LocalDemoJwtDecoderConfig(stagingEnv);

        assertThatThrownBy(stagingConfig::validateSafeEnvironment)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FATAL SECURITY VIOLATION");
    }
}
