package com.nirikshan.test.isolation;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.Environment;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fail-closed ApplicationContextInitializer ensuring that database integration tests
 * strictly and exclusively connect to the dedicated test database ('nirikshan_test_db').
 *
 * Lifecycle guarantee:
 * Executes during Spring ApplicationContext preparation, before bean instantiation,
 * before DataSource creation, before HikariCP socket binding, and before Flyway migration execution.
 *
 * De-duplication:
 * Registered globally on the test classpath via META-INF/spring.factories and idempotent
 * against redundant class-level @ContextConfiguration declarations.
 */
public class DatabaseTestIsolationGuard implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private static final Logger log = LoggerFactory.getLogger(DatabaseTestIsolationGuard.class);

    public static final String EXPECTED_TEST_DATABASE_NAME = "nirikshan_test_db";
    public static final String FORBIDDEN_DEV_DATABASE_NAME = "nirikshan_db";
    public static final String GUARD_APPLIED_ATTRIBUTE = "com.nirikshan.test.isolation.DatabaseTestIsolationGuard.APPLIED";

    // Matches jdbc:postgresql://[hosts]/databaseName[?params] or jdbc:postgresql:/databaseName[?params]
    private static final Pattern POSTGRES_JDBC_PATTERN = Pattern.compile(
            "^jdbc:postgresql:(?://[^/]+/|/)?([a-zA-Z0-9_\\-]+)(?:\\?.*)?$",
            Pattern.CASE_INSENSITIVE
    );

    // Sensitive query parameter substring pattern (case-insensitive)
    // Covers password, passwd, pwd, secret, token, access_token, refresh_token, client_secret,
    // api_key, apikey, key, sslkey, privatekey, auth, credential, credentials, cred
    private static final Pattern SENSITIVE_PARAM_PATTERN = Pattern.compile(
            "(?i).*(pass|pwd|secret|token|key|auth|cred).*"
    );

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        // De-duplication check: prevent duplicate execution if both global spring.factories
        // and class-level @ContextConfiguration initializers are evaluated
        if (applicationContext.getBeanFactory().containsSingleton(GUARD_APPLIED_ATTRIBUTE)) {
            log.debug("DatabaseTestIsolationGuard already applied to this context; skipping redundant execution.");
            return;
        }

        Environment env = applicationContext.getEnvironment();
        String rawUrl = env.getProperty("spring.datasource.url");

        validateDatabaseUrl(rawUrl);

        applicationContext.getBeanFactory().registerSingleton(GUARD_APPLIED_ATTRIBUTE, Boolean.TRUE);
    }

    /**
     * Validates the provided JDBC URL. Throws IllegalStateException if invalid, missing, or non-test database.
     * Never leaks raw URL query values, user credentials, or unparsed inputs in exception messages.
     *
     * @param rawUrl The raw spring.datasource.url value
     */
    public static void validateDatabaseUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            throw new IllegalStateException(
                    "DATABASE ISOLATION ERROR: 'spring.datasource.url' is missing or blank. " +
                    "Tests must explicitly target the dedicated test database: " + EXPECTED_TEST_DATABASE_NAME
            );
        }

        String trimmed = rawUrl.trim();

        // Enforce PostgreSQL protocol
        if (!trimmed.toLowerCase().startsWith("jdbc:postgresql:")) {
            String scheme = extractProtocolScheme(trimmed);
            throw new IllegalStateException(
                    "DATABASE ISOLATION ERROR: Non-PostgreSQL JDBC URL detected (scheme: '" + scheme + "'). " +
                    "Tests must strictly use PostgreSQL targeting: " + EXPECTED_TEST_DATABASE_NAME
            );
        }

        String dbName = extractDatabaseName(trimmed);
        if (dbName == null || dbName.trim().isEmpty()) {
            throw new IllegalStateException(
                    "DATABASE ISOLATION ERROR: Unable to parse valid target database name from JDBC URL. " +
                    "Tests must strictly target dedicated test database: " + EXPECTED_TEST_DATABASE_NAME
            );
        }

        // Explicitly reject development database
        if (FORBIDDEN_DEV_DATABASE_NAME.equalsIgnoreCase(dbName)) {
            throw new IllegalStateException(
                    "FATAL DATABASE ISOLATION ERROR: Connection to development database '" +
                    FORBIDDEN_DEV_DATABASE_NAME + "' is strictly forbidden in test profile! " +
                    "Tests must ONLY target: " + EXPECTED_TEST_DATABASE_NAME
            );
        }

        // Explicitly require exact match for expected test database
        if (!EXPECTED_TEST_DATABASE_NAME.equalsIgnoreCase(dbName)) {
            throw new IllegalStateException(
                    "DATABASE ISOLATION ERROR: Invalid target database '" + dbName + "'. " +
                    "Database tests must strictly target dedicated test database: " + EXPECTED_TEST_DATABASE_NAME
            );
        }

        log.info("Database test isolation guard passed: validated target database '{}'", EXPECTED_TEST_DATABASE_NAME);
    }

    /**
     * Extracts the database name component from the JDBC URL.
     *
     * @param jdbcUrl The JDBC URL
     * @return Extracted database name, or null if cannot be parsed
     */
    public static String extractDatabaseName(String jdbcUrl) {
        if (jdbcUrl == null) {
            return null;
        }

        Matcher matcher = POSTGRES_JDBC_PATTERN.matcher(jdbcUrl.trim());
        if (matcher.matches()) {
            return matcher.group(1);
        }

        // Secondary fallback parsing: path segment between last '/' and optional '?' or '#'
        int slashIdx = jdbcUrl.lastIndexOf('/');
        if (slashIdx != -1 && slashIdx < jdbcUrl.length() - 1) {
            String path = jdbcUrl.substring(slashIdx + 1);
            int qIdx = path.indexOf('?');
            int hIdx = path.indexOf('#');
            int endIdx = -1;
            if (qIdx != -1 && hIdx != -1) {
                endIdx = Math.min(qIdx, hIdx);
            } else if (qIdx != -1) {
                endIdx = qIdx;
            } else if (hIdx != -1) {
                endIdx = hIdx;
            }
            String candidate = endIdx != -1 ? path.substring(0, endIdx) : path;
            if (!candidate.trim().isEmpty()) {
                return candidate.trim();
            }
        }

        return null;
    }

    /**
     * Extracts a safe protocol scheme descriptor without query parameters or credentials.
     *
     * @param jdbcUrl The raw JDBC URL
     * @return Extracted scheme descriptor (e.g. 'jdbc:mysql'), or 'unknown'
     */
    public static String extractProtocolScheme(String jdbcUrl) {
        if (jdbcUrl == null || jdbcUrl.trim().isEmpty()) {
            return "unknown";
        }
        String clean = jdbcUrl.trim();
        int colonSlash = clean.indexOf("://");
        if (colonSlash != -1) {
            return clean.substring(0, colonSlash);
        }
        int slashIdx = clean.indexOf('/');
        if (slashIdx != -1) {
            return clean.substring(0, slashIdx);
        }
        int qIdx = clean.indexOf('?');
        if (qIdx != -1) {
            return clean.substring(0, qIdx);
        }
        return "unknown";
    }

    /**
     * Sanitizes a JDBC URL for safe inclusion in logs/diagnostics, stripping embedded credentials
     * from authority userinfo, percent-encoded parameter keys, and query parameters.
     *
     * @param url The raw JDBC URL
     * @return Sanitized URL string
     */
    public static String sanitizeUrl(String url) {
        if (url == null) {
            return "null";
        }
        if (url.trim().isEmpty()) {
            return "";
        }

        // 1. Redact authority user:password@
        String sanitized = url.replaceAll("://[^/]+@", "://***:***@");

        // 2. Separate query string and fragment
        int qIdx = sanitized.indexOf('?');
        if (qIdx == -1) {
            // Check for fragment without query string
            int hIdx = sanitized.indexOf('#');
            if (hIdx != -1) {
                String base = sanitized.substring(0, hIdx);
                String fragment = sanitized.substring(hIdx + 1);
                return base + "#" + (isSensitiveParam(fragment) ? "***" : fragment);
            }
            return sanitized;
        }

        String base = sanitized.substring(0, qIdx);
        String remainder = sanitized.substring(qIdx + 1);

        String fragment = "";
        int hashIdx = remainder.indexOf('#');
        if (hashIdx != -1) {
            String rawFragment = remainder.substring(hashIdx + 1);
            remainder = remainder.substring(0, hashIdx);
            fragment = "#" + (isSensitiveParam(rawFragment) ? "***" : rawFragment);
        }

        String[] pairs = remainder.split("&", -1);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < pairs.length; i++) {
            if (i > 0) {
                sb.append("&");
            }
            String pair = pairs[i];
            int eqIdx = pair.indexOf('=');
            if (eqIdx != -1) {
                String key = pair.substring(0, eqIdx);
                if (isSensitiveParam(key)) {
                    sb.append(key).append("=***");
                } else {
                    sb.append(pair);
                }
            } else {
                if (isSensitiveParam(pair)) {
                    sb.append("***");
                } else {
                    sb.append(pair);
                }
            }
        }

        return base + "?" + sb.toString() + fragment;
    }

    /**
     * Safely decodes a percent-encoded string using UTF-8.
     * If malformed, returns the raw input so standard regex matching still applies.
     *
     * @param input Raw key or parameter token
     * @return UTF-8 decoded string, or input if malformed
     */
    public static String safeUrlDecode(String input) {
        if (input == null || input.isEmpty()) {
            return "";
        }
        try {
            return URLDecoder.decode(input, StandardCharsets.UTF_8);
        } catch (IllegalArgumentException e) {
            return input;
        }
    }

    /**
     * Case-insensitively determines if a query parameter key represents a sensitive credential,
     * evaluating both raw and percent-decoded representations.
     *
     * @param key Parameter name or token
     * @return true if sensitive, false otherwise
     */
    public static boolean isSensitiveParam(String key) {
        if (key == null || key.trim().isEmpty()) {
            return false;
        }
        String raw = key.trim();
        if (SENSITIVE_PARAM_PATTERN.matcher(raw).matches()) {
            return true;
        }
        String decoded = safeUrlDecode(raw).trim();
        return SENSITIVE_PARAM_PATTERN.matcher(decoded).matches();
    }
}
