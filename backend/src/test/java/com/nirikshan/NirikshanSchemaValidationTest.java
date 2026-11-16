package com.nirikshan;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Spring Boot context and schema validation test for NIRIKSHAN.
 *
 * When executed against the target PostgreSQL/PostGIS database:
 * 1. Boots the Spring Boot ApplicationContext.
 * 2. Flyway executes V1__initial_schema.sql (PostGIS extension, uuid-ossp, tables, indexes).
 * 3. Hibernate validates all 23 JPA entities against the database schema using 'ddl-auto: validate'.
 *
 * Note: Requires live PostgreSQL with PostGIS extension (e.g. docker-compose postgres-postgis service).
 */
@SpringBootTest
class NirikshanSchemaValidationTest {

    @Test
    void contextLoadsAndSchemaValidates() {
        // Assert Spring context startup and entity schema validation succeed cleanly.
    }
}
