package com.manuelleoni.portfolio.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Starts a throwaway PostgreSQL container and wires the application's data source to it.
 *
 * <p>{@link ServiceConnection} publishes the container's JDBC URL and credentials as connection
 * details, which take precedence over the {@code spring.datasource.*} properties, so Flyway and
 * JPA run against the same database engine and major version as production
 * ({@code docker-compose.yml}).
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresContainerConfiguration {

    static final DockerImageName POSTGRES_IMAGE = DockerImageName.parse("postgres:17-alpine")
            .asCompatibleSubstituteFor("postgres");

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgresContainer() {
        return new PostgreSQLContainer<>(POSTGRES_IMAGE);
    }
}
