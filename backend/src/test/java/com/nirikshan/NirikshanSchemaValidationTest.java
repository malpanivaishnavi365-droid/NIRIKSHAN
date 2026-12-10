package com.nirikshan;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

/**
 * Spring Boot context and schema validation test for NIRIKSHAN.
 *
 * When executed against the target PostgreSQL/PostGIS database:
 * 1. DatabaseTestIsolationGuard validates that the datasource strictly targets 'nirikshan_test_db'.
 * 2. Boots the Spring Boot ApplicationContext.
 * 3. Flyway executes V1__initial_schema.sql (PostGIS extension, uuid-ossp, tables, indexes).
 * 4. Hibernate validates all JPA entities against the database schema using 'ddl-auto: validate'.
 *
 * Note: Requires live PostgreSQL with PostGIS extension on dedicated test database.
 */
@SpringBootTest
@ActiveProfiles("test")
class NirikshanSchemaValidationTest {

    @Test
    void contextLoadsAndSchemaValidates() {
        // Assert Spring context startup and entity schema validation succeed cleanly.
    }
}
