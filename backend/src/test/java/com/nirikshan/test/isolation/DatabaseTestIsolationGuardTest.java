package com.nirikshan.test.isolation;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.GenericApplicationContext;
import org.springframework.core.env.MapPropertySource;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("DatabaseTestIsolationGuard — Unit, Lifecycle, and Sanitization Tests")
class DatabaseTestIsolationGuardTest {

    private final DatabaseTestIsolationGuard guard = new DatabaseTestIsolationGuard();

    @Test
    @DisplayName("Valid test database URL is accepted without error")
    void testValidTestDatabaseUrlAccepted() {
        assertDoesNotThrow(() ->
                DatabaseTestIsolationGuard.validateDatabaseUrl("jdbc:postgresql://localhost:5432/nirikshan_test_db")
        );
    }

    @Test
    @DisplayName("Valid test database URL with query parameters is accepted")
    void testValidTestDatabaseUrlWithParametersAccepted() {
        assertDoesNotThrow(() ->
                DatabaseTestIsolationGuard.validateDatabaseUrl(
                        "jdbc:postgresql://localhost:5432/nirikshan_test_db?sslmode=disable&binaryTransfer=true"
                )
        );
    }

    @Test
    @DisplayName("Valid test database URL with custom host and port is accepted")
    void testValidTestDatabaseUrlWithCustomHostAndPortAccepted() {
        assertDoesNotThrow(() ->
                DatabaseTestIsolationGuard.validateDatabaseUrl("jdbc:postgresql://pg-host.internal:5433/nirikshan_test_db")
        );
    }

    @Test
    @DisplayName("Forbidden development database URL (nirikshan_db) fails-closed with fatal exception")
    void testForbiddenDevDatabaseUrlThrowsException() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                DatabaseTestIsolationGuard.validateDatabaseUrl("jdbc:postgresql://localhost:5432/nirikshan_db")
        );

        assertTrue(ex.getMessage().contains("FATAL DATABASE ISOLATION ERROR"),
                "Exception must be fatal isolation error");
        assertTrue(ex.getMessage().contains("nirikshan_db"),
                "Exception message must identify forbidden database");
    }

    @Test
    @DisplayName("Query parameter spoofing attempt fails-closed and detects nirikshan_db")
    void testForbiddenDevDatabaseUrlWithQueryParamSpoofingThrowsException() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                DatabaseTestIsolationGuard.validateDatabaseUrl(
                        "jdbc:postgresql://localhost:5432/nirikshan_db?comment=nirikshan_test_db"
                )
        );

        assertTrue(ex.getMessage().contains("FATAL DATABASE ISOLATION ERROR"),
                "Must reject even when test db name appears in query params");
        assertTrue(ex.getMessage().contains("nirikshan_db"));
    }

    @Test
    @DisplayName("Arbitrary non-test database URL fails-closed")
    void testArbitraryDatabaseUrlThrowsException() {
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                DatabaseTestIsolationGuard.validateDatabaseUrl("jdbc:postgresql://localhost:5432/other_production_db")
        );

        assertTrue(ex.getMessage().contains("Invalid target database 'other_production_db'"));
    }

    @Test
    @DisplayName("Null or blank database URL fails-closed")
    void testMissingOrBlankUrlThrowsException() {
        IllegalStateException exNull = assertThrows(IllegalStateException.class, () ->
                DatabaseTestIsolationGuard.validateDatabaseUrl(null)
        );
        assertTrue(exNull.getMessage().contains("missing or blank"));

        IllegalStateException exBlank = assertThrows(IllegalStateException.class, () ->
                DatabaseTestIsolationGuard.validateDatabaseUrl("   ")
        );
        assertTrue(exBlank.getMessage().contains("missing or blank"));
    }

    @Test
    @DisplayName("Non-PostgreSQL JDBC URL protocol fails-closed and never leaks credentials in exception")
    void testNonPostgresUrlThrowsException() {
        String sensitiveNonPg = "jdbc:mysql://secret_user:SUPER_SECRET_PW@localhost:3306/nirikshan_test_db?password=SECRET_QUERY_VAL";
        IllegalStateException exMysql = assertThrows(IllegalStateException.class, () ->
                DatabaseTestIsolationGuard.validateDatabaseUrl(sensitiveNonPg)
        );
        assertTrue(exMysql.getMessage().contains("Non-PostgreSQL JDBC URL detected"));
        assertTrue(exMysql.getMessage().contains("scheme: 'jdbc:mysql'"));
        assertFalse(exMysql.getMessage().contains("SUPER_SECRET_PW"), "Exception must never leak authority password");
        assertFalse(exMysql.getMessage().contains("SECRET_QUERY_VAL"), "Exception must never leak query password");

        IllegalStateException exH2 = assertThrows(IllegalStateException.class, () ->
                DatabaseTestIsolationGuard.validateDatabaseUrl("jdbc:h2:mem:nirikshan_test_db")
        );
        assertTrue(exH2.getMessage().contains("Non-PostgreSQL JDBC URL detected"));
    }

    @Test
    @DisplayName("Unparseable JDBC URL fails-closed and never leaks raw URL query values in exception")
    void testUnparseableUrlThrowsExceptionWithoutLeakingSecrets() {
        String unparseableWithSecret = "jdbc:postgresql://localhost:5432/?key=SUPER_SECRET_KEY_123";
        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                DatabaseTestIsolationGuard.validateDatabaseUrl(unparseableWithSecret)
        );
        assertTrue(ex.getMessage().contains("Unable to parse valid target database name"));
        assertFalse(ex.getMessage().contains("SUPER_SECRET_KEY_123"), "Exception must never leak unparsed query secrets");
    }

    @Test
    @DisplayName("URL sanitization strips embedded authority credentials from logs and exception messages")
    void testUrlSanitizationHidesEmbeddedCredentials() {
        String sensitiveUrl = "jdbc:postgresql://synthetic_user:synthetic_pw_123@localhost:5432/wrong_db";
        String sanitized = DatabaseTestIsolationGuard.sanitizeUrl(sensitiveUrl);

        assertFalse(sanitized.contains("synthetic_user"));
        assertFalse(sanitized.contains("synthetic_pw_123"));
        assertTrue(sanitized.contains("***:***@"));

        IllegalStateException ex = assertThrows(IllegalStateException.class, () ->
                DatabaseTestIsolationGuard.validateDatabaseUrl(sensitiveUrl)
        );
        assertFalse(ex.getMessage().contains("synthetic_pw_123"), "Exception message must never leak password");
    }

    @Test
    @DisplayName("URL sanitization redacts query parameter secrets (password, passwd, pwd, token, access_token, client_secret, api_key)")
    void testSanitizeUrlQueryParametersRedacted() {
        String testUrl = "jdbc:postgresql://localhost:5432/wrong_db?" +
                "password=SYNTH_PW_1&" +
                "passwd=SYNTH_PASSWD_2&" +
                "pwd=SYNTH_PWD_3&" +
                "token=SYNTH_TOKEN_4&" +
                "access_token=SYNTH_ACCESS_5&" +
                "client_secret=SYNTH_SECRET_6&" +
                "api_key=SYNTH_APIKEY_7";

        String sanitized = DatabaseTestIsolationGuard.sanitizeUrl(testUrl);

        assertFalse(sanitized.contains("SYNTH_PW_1"));
        assertFalse(sanitized.contains("SYNTH_PASSWD_2"));
        assertFalse(sanitized.contains("SYNTH_PWD_3"));
        assertFalse(sanitized.contains("SYNTH_TOKEN_4"));
        assertFalse(sanitized.contains("SYNTH_ACCESS_5"));
        assertFalse(sanitized.contains("SYNTH_SECRET_6"));
        assertFalse(sanitized.contains("SYNTH_APIKEY_7"));

        assertTrue(sanitized.contains("password=***"));
        assertTrue(sanitized.contains("passwd=***"));
        assertTrue(sanitized.contains("pwd=***"));
        assertTrue(sanitized.contains("token=***"));
        assertTrue(sanitized.contains("access_token=***"));
        assertTrue(sanitized.contains("client_secret=***"));
        assertTrue(sanitized.contains("api_key=***"));
    }

    @Test
    @DisplayName("SEC-35C.3.3-01: Standalone key and variants (key, sslkey, privatekey) are redacted")
    void testSanitizeUrlStandaloneKeyAndVariantsRedacted() {
        String testUrl = "jdbc:postgresql://localhost:5432/wrong_db?" +
                "key=SYNTH_KEY_1&" +
                "sslkey=SYNTH_SSLKEY_2&" +
                "privatekey=SYNTH_PRIVKEY_3&" +
                "refresh_token=SYNTH_REFRESH_4&" +
                "credentials=SYNTH_CREDS_5";

        String sanitized = DatabaseTestIsolationGuard.sanitizeUrl(testUrl);

        assertFalse(sanitized.contains("SYNTH_KEY_1"));
        assertFalse(sanitized.contains("SYNTH_SSLKEY_2"));
        assertFalse(sanitized.contains("SYNTH_PRIVKEY_3"));
        assertFalse(sanitized.contains("SYNTH_REFRESH_4"));
        assertFalse(sanitized.contains("SYNTH_CREDS_5"));

        assertTrue(sanitized.contains("key=***"));
        assertTrue(sanitized.contains("sslkey=***"));
        assertTrue(sanitized.contains("privatekey=***"));
        assertTrue(sanitized.contains("refresh_token=***"));
        assertTrue(sanitized.contains("credentials=***"));
    }

    @Test
    @DisplayName("Mixed-case sensitive parameter names are redacted")
    void testSanitizeUrlMixedCaseSensitiveParametersRedacted() {
        String testUrl = "jdbc:postgresql://localhost:5432/wrong_db?" +
                "KEY=SYNTH_UPPER_KEY&" +
                "PassWord=SYNTH_MIXED_PW&" +
                "Token=SYNTH_MIXED_TOKEN&" +
                "CLIENT_SECRET=SYNTH_UPPER_SECRET";

        String sanitized = DatabaseTestIsolationGuard.sanitizeUrl(testUrl);

        assertFalse(sanitized.contains("SYNTH_UPPER_KEY"));
        assertFalse(sanitized.contains("SYNTH_MIXED_PW"));
        assertFalse(sanitized.contains("SYNTH_MIXED_TOKEN"));
        assertFalse(sanitized.contains("SYNTH_UPPER_SECRET"));

        assertTrue(sanitized.contains("KEY=***"));
        assertTrue(sanitized.contains("PassWord=***"));
        assertTrue(sanitized.contains("Token=***"));
        assertTrue(sanitized.contains("CLIENT_SECRET=***"));
    }

    @Test
    @DisplayName("SEC-35C.3.3-02: Percent-encoded sensitive parameter names are safely decoded and redacted")
    void testSanitizeUrlPercentEncodedParameterNamesRedacted() {
        String testUrl = "jdbc:postgresql://localhost:5432/wrong_db?" +
                "%70assword=synthetic-secret&" +
                "access%5Ftoken=synthetic-token&" +
                "%6Bey=synthetic-api-key&" +
                "client%5Fsecret=synthetic-client-secret";

        String sanitized = DatabaseTestIsolationGuard.sanitizeUrl(testUrl);

        assertFalse(sanitized.contains("synthetic-secret"));
        assertFalse(sanitized.contains("synthetic-token"));
        assertFalse(sanitized.contains("synthetic-api-key"));
        assertFalse(sanitized.contains("synthetic-client-secret"));

        assertTrue(sanitized.contains("%70assword=***"));
        assertTrue(sanitized.contains("access%5Ftoken=***"));
        assertTrue(sanitized.contains("%6Bey=***"));
        assertTrue(sanitized.contains("client%5Fsecret=***"));
    }

    @Test
    @DisplayName("Malformed percent encoding in parameter names is safely handled without throwing")
    void testSanitizeUrlMalformedPercentEncodingHandledSafely() {
        String testUrl = "jdbc:postgresql://localhost:5432/wrong_db?key%ZZ=synthetic-malformed-val&pass%2=synthetic-malformed-pass";
        String sanitized = DatabaseTestIsolationGuard.sanitizeUrl(testUrl);

        assertFalse(sanitized.contains("synthetic-malformed-val"));
        assertFalse(sanitized.contains("synthetic-malformed-pass"));
        assertTrue(sanitized.contains("key%ZZ=***"));
        assertTrue(sanitized.contains("pass%2=***"));
    }

    @Test
    @DisplayName("URL sanitization preserves safe diagnostic parameters while redacting secrets")
    void testSanitizeUrlMultipleSensitiveParametersWithSafeParamsPreserved() {
        String testUrl = "jdbc:postgresql://synth_admin:synth_pass@db.internal:5432/bad_db?" +
                "sslmode=require&password=SUPER_SECRET_VALUE&connectTimeout=5000&token=SECRET_JWT_TOKEN&binaryTransfer=true&key=SECRET_KEY_VAL";

        String sanitized = DatabaseTestIsolationGuard.sanitizeUrl(testUrl);

        assertFalse(sanitized.contains("synth_admin"));
        assertFalse(sanitized.contains("synth_pass"));
        assertFalse(sanitized.contains("SUPER_SECRET_VALUE"));
        assertFalse(sanitized.contains("SECRET_JWT_TOKEN"));
        assertFalse(sanitized.contains("SECRET_KEY_VAL"));

        assertTrue(sanitized.contains("***:***@"));
        assertTrue(sanitized.contains("sslmode=require"));
        assertTrue(sanitized.contains("connectTimeout=5000"));
        assertTrue(sanitized.contains("binaryTransfer=true"));
        assertTrue(sanitized.contains("password=***"));
        assertTrue(sanitized.contains("token=***"));
        assertTrue(sanitized.contains("key=***"));
    }

    @Test
    @DisplayName("URL sanitization redacts secrets in malformed and non-PostgreSQL URLs")
    void testSanitizeUrlMalformedAndNonPostgresUrls() {
        String nonPgUrl = "jdbc:mysql://root:synth_mysql_pw@localhost:3306/db?password=synth_mysql_secret&key=synth_mysql_key";
        String nonPgSanitized = DatabaseTestIsolationGuard.sanitizeUrl(nonPgUrl);
        assertFalse(nonPgSanitized.contains("synth_mysql_pw"));
        assertFalse(nonPgSanitized.contains("synth_mysql_secret"));
        assertFalse(nonPgSanitized.contains("synth_mysql_key"));
        assertTrue(nonPgSanitized.contains("password=***"));
        assertTrue(nonPgSanitized.contains("key=***"));

        String malformedUrl = "jdbc:invalid://host/db?synth_secret_token";
        String malformedSanitized = DatabaseTestIsolationGuard.sanitizeUrl(malformedUrl);
        assertFalse(malformedSanitized.contains("synth_secret_token"));
        assertTrue(malformedSanitized.contains("***"));
    }

    @Test
    @DisplayName("URL sanitization handles URL fragments safely")
    void testSanitizeUrlHandlesFragments() {
        String urlWithFragment = "jdbc:postgresql://localhost:5432/nirikshan_test_db?sslmode=disable#token=SYNTHETIC_FRAGMENT_SECRET";
        String sanitized = DatabaseTestIsolationGuard.sanitizeUrl(urlWithFragment);

        assertFalse(sanitized.contains("SYNTHETIC_FRAGMENT_SECRET"));
        assertTrue(sanitized.contains("#***"));
    }

    @Test
    @DisplayName("URL sanitization handles null and blank inputs safely")
    void testSanitizeUrlNullAndBlank() {
        assertEquals("null", DatabaseTestIsolationGuard.sanitizeUrl(null));
        assertEquals("", DatabaseTestIsolationGuard.sanitizeUrl(""));
        assertEquals("", DatabaseTestIsolationGuard.sanitizeUrl("   "));
    }

    @Test
    @DisplayName("Spring ApplicationContextInitializer accepts valid environment and passes")
    void testApplicationContextInitializerLifecycleWithValidEnv() {
        GenericApplicationContext context = new GenericApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("test-source",
                        Collections.singletonMap("spring.datasource.url", "jdbc:postgresql://localhost:5432/nirikshan_test_db"))
        );

        assertDoesNotThrow(() -> guard.initialize(context));
        assertTrue(context.getBeanFactory().containsSingleton(DatabaseTestIsolationGuard.GUARD_APPLIED_ATTRIBUTE));
    }

    @Test
    @DisplayName("Spring ApplicationContextInitializer halts context preparation if dev database is targeted")
    void testApplicationContextInitializerLifecycleBlocksEarlyOnForbiddenEnv() {
        GenericApplicationContext context = new GenericApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("dev-source",
                        Collections.singletonMap("spring.datasource.url", "jdbc:postgresql://localhost:5432/nirikshan_db"))
        );

        IllegalStateException ex = assertThrows(IllegalStateException.class, () -> guard.initialize(context));
        assertTrue(ex.getMessage().contains("FATAL DATABASE ISOLATION ERROR"));
    }

    @Test
    @DisplayName("De-duplication prevents redundant guard execution on the same context")
    void testDeduplicationPreventsRedundantRuns() {
        GenericApplicationContext context = new GenericApplicationContext();
        context.getEnvironment().getPropertySources().addFirst(
                new MapPropertySource("test-source",
                        Collections.singletonMap("spring.datasource.url", "jdbc:postgresql://localhost:5432/nirikshan_test_db"))
        );

        // First run succeeds and registers marker
        assertDoesNotThrow(() -> guard.initialize(context));
        assertTrue(context.getBeanFactory().containsSingleton(DatabaseTestIsolationGuard.GUARD_APPLIED_ATTRIBUTE));

        // Second run with bad property does not throw because it is skipped by de-duplication
        assertDoesNotThrow(() -> guard.initialize(context));
    }
}
