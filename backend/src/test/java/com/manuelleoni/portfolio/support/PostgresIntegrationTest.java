package com.manuelleoni.portfolio.support;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * Marks a full application test that runs against a real PostgreSQL started by Testcontainers.
 *
 * <p>Every class using this annotation gets an identical Spring test configuration, so the
 * application context, and with it the database container, is created once and shared across
 * all of them. Name such classes {@code *IT}: they need Docker and run with Maven Failsafe.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@SpringBootTest
@AutoConfigureMockMvc
@Import(PostgresContainerConfiguration.class)
public @interface PostgresIntegrationTest {
}
