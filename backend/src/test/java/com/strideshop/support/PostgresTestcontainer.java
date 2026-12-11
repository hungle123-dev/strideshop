package com.strideshop.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * A real PostgreSQL for integration tests (docs/09: no H2). {@code @ServiceConnection} points the
 * datasource at the container, and Flyway runs the same migrations as production on start-up.
 * Import it with {@code @Import(PostgresTestcontainer.class)}; tests sharing a Spring context share
 * one container.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresTestcontainer {

    /** Same major version as docker-compose and ADR-0002. */
    public static final String IMAGE = "postgres:16-alpine";

    @Bean
    @ServiceConnection
    PostgreSQLContainer postgres() {
        return new PostgreSQLContainer(IMAGE);
    }
}
