package com.manuelleoni.portfolio;

import org.springframework.boot.SpringApplication;

import com.manuelleoni.portfolio.support.PostgresContainerConfiguration;

/**
 * Runs the API locally against a PostgreSQL container started by Testcontainers, so no database
 * has to be installed or started by hand: {@code mvn spring-boot:test-run}.
 */
public class TestPortfolioTrackerApplication {

    public static void main(String[] args) {
        SpringApplication.from(PortfolioTrackerApplication::main)
                .with(PostgresContainerConfiguration.class)
                .run(args);
    }
}
