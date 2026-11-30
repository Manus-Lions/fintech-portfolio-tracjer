# ADR 0002: Test against real PostgreSQL with Testcontainers, keep H2 for fast feedback

- Status: accepted
- Date: 2026-11-30

## Context

Until now every API test ran on H2 in PostgreSQL compatibility mode. H2 is fast and needs no
setup, but it only approximates PostgreSQL: SQL dialect details, `NUMERIC` rounding and scale,
time zone handling, constraint error codes and the Flyway migrations themselves can behave
differently. A migration that works on H2 and fails on PostgreSQL would only be caught at
deployment.

## Decision

- Add Testcontainers and run integration tests (`*IT`) against `postgres:17-alpine`, the same
  major version as `docker-compose.yml`, using Spring Boot's `@ServiceConnection`.
- Run them with Maven Failsafe in `mvn verify`, so CI always exercises the production engine.
- Keep the H2-backed tests (`*Test`) with Surefire. The API scenarios live in one abstract class
  and run on both databases, so they cannot drift apart.
- Share one container per test JVM through a single meta-annotation, `@PostgresIntegrationTest`,
  which gives every IT the same Spring context.

## Consequences

- Schema and query regressions specific to PostgreSQL fail the build.
- `mvn verify` needs Docker. Developers without it can run `mvn verify -DskipITs`.
- The integration phase adds a few seconds for the container start, paid once per build.
- `mvn spring-boot:test-run` starts the API on a throwaway PostgreSQL, with no manual setup.
