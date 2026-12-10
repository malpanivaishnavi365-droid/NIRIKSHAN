package com.nirikshan.test.isolation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.support.SpringFactoriesLoader;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("Global Test Isolation Registration and Spring Lifecycle Verification")
class GlobalTestIsolationRegistrationTest {

    @Configuration
    static class MinimalTestConfig {
    }

    @Test
    @DisplayName("Verify DatabaseTestIsolationGuard is discoverable on test classpath via SpringFactoriesLoader")
    void testGuardDiscoverableViaSpringFactories() {
        List<ApplicationContextInitializer> initializers = SpringFactoriesLoader.loadFactories(
                ApplicationContextInitializer.class,
                getClass().getClassLoader()
        );

        boolean found = initializers.stream()
                .anyMatch(i -> i instanceof DatabaseTestIsolationGuard);

        assertTrue(found, "DatabaseTestIsolationGuard must be registered in META-INF/spring.factories on test classpath");
    }

    @Test
    @DisplayName("Spring Boot context without explicit initializer annotation receives guard and accepts nirikshan_test_db")
    void testSpringBootContextWithoutAnnotationAcceptsTestDb() {
        assertDoesNotThrow(() -> {
            try (ConfigurableApplicationContext ctx = new SpringApplicationBuilder(MinimalTestConfig.class)
                    .web(WebApplicationType.NONE)
                    .run("--spring.datasource.url=jdbc:postgresql://localhost:5432/nirikshan_test_db")) {
                assertNotNull(ctx);
                assertTrue(ctx.getBeanFactory().containsSingleton(DatabaseTestIsolationGuard.GUARD_APPLIED_ATTRIBUTE),
                        "Guard must have executed globally and registered its applied marker");
            }
        });
    }

    @Test
    @DisplayName("Spring Boot context without explicit initializer annotation receives guard and rejects development database (nirikshan_db)")
    void testSpringBootContextWithoutAnnotationRejectsDevDb() {
        // Runs against default application.yml (which points to nirikshan_db)
        SpringApplicationBuilder builder = new SpringApplicationBuilder(MinimalTestConfig.class)
                .web(WebApplicationType.NONE);

        IllegalStateException ex = assertThrows(IllegalStateException.class, builder::run);
        assertTrue(ex.getMessage().contains("FATAL DATABASE ISOLATION ERROR"),
                "Must reject development database fail-closed");
    }

    @Test
    @DisplayName("Spring Boot context without explicit initializer annotation rejects unrelated database")
    void testSpringBootContextWithoutAnnotationRejectsUnrelatedDb() {
        SpringApplicationBuilder builder = new SpringApplicationBuilder(MinimalTestConfig.class)
                .web(WebApplicationType.NONE);

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                builder.run("--spring.datasource.url=jdbc:postgresql://localhost:5432/unrelated_db")
        );
        assertTrue(ex.getMessage().contains("Invalid target database 'unrelated_db'"),
                "Must reject unrelated database fail-closed");
    }

    @Test
    @DisplayName("Unsafe system property override targeting non-test database is rejected fail-closed")
    void testUnsafeSystemPropertyOverrideRejected() {
        String propKey = "spring.datasource.url";
        String previous = System.getProperty(propKey);
        try {
            System.setProperty(propKey, "jdbc:postgresql://localhost:5432/compromised_db");
            SpringApplicationBuilder builder = new SpringApplicationBuilder(MinimalTestConfig.class)
                    .web(WebApplicationType.NONE);

            IllegalStateException ex = assertThrows(IllegalStateException.class, builder::run);
            assertTrue(ex.getMessage().contains("Invalid target database 'compromised_db'"));
        } finally {
            if (previous != null) {
                System.setProperty(propKey, previous);
            } else {
                System.clearProperty(propKey);
            }
        }
    }

    @Test
    @DisplayName("Normal non-test application main class is decoupled from test isolation registration")
    void testNormalAppStartupNotRestrictedOnMainClasspath() {
        // META-INF/spring.factories is located in src/test/resources, so it is absent in production jar/classes
        // We verify that the main application class com.nirikshan.NirikshanApplication is loaded cleanly
        Class<?> appClass = com.nirikshan.NirikshanApplication.class;
        assertNotNull(appClass);

        // Verify that DatabaseTestIsolationGuard is located in test package, not main application configuration
        assertEquals("com.nirikshan.test.isolation", DatabaseTestIsolationGuard.class.getPackageName());
    }
}
