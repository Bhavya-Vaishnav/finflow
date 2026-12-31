package com.finflow.identity;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/** Real PostgreSQL, initialised by the same role script that Docker Compose uses (NFR-TEST-003). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
abstract class AbstractPostgresIT {

    static final String TEST_PASSWORD = "test-only";

    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18")
            .withEnv("IDENTITY_MIGRATOR_PASSWORD", TEST_PASSWORD)
            .withEnv("IDENTITY_APP_PASSWORD", TEST_PASSWORD)
            .withEnv("FINANCE_MIGRATOR_PASSWORD", TEST_PASSWORD)
            .withEnv("FINANCE_APP_PASSWORD", TEST_PASSWORD)
            .withCopyFileToContainer(
                    MountableFile.forHostPath("../../deploy/compose/postgres-init/01-roles.sh", 0755),
                    "/docker-entrypoint-initdb.d/01-roles.sh");

    static {
        // One container for the whole test run; Testcontainers removes it at JVM exit.
        POSTGRES.start();
    }

    static String jdbcUrl(String database) {
        return "jdbc:postgresql://%s:%d/%s".formatted(
                POSTGRES.getHost(), POSTGRES.getMappedPort(5432), database);
    }

    @DynamicPropertySource
    static void databaseProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> jdbcUrl("identity"));
        registry.add("spring.datasource.password", () -> TEST_PASSWORD);
        registry.add("spring.flyway.password", () -> TEST_PASSWORD);
    }
}
