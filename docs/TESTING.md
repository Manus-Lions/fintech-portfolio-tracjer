# Testing

The backend has three kinds of automated tests, all run by `mvn verify`.

| Kind | Naming | Runner | Database | Needs Docker |
|------|--------|--------|----------|--------------|
| Unit tests of pure domain logic | `*Test` | Surefire (`test` phase) | none | no |
| API tests, fast loop | `*Test` | Surefire (`test` phase) | H2 in PostgreSQL mode | no |
| Integration tests | `*IT` | Failsafe (`integration-test` phase) | PostgreSQL 17 via Testcontainers | yes |

```bash
cd backend
mvn verify             # everything (Docker must be running)
mvn verify -DskipITs   # unit + H2 tests only
mvn test               # same as above, stops before packaging
mvn spring-boot:test-run   # run the API on a throwaway PostgreSQL container
```

## How the PostgreSQL tests are wired

- `support/PostgresContainerConfiguration` declares a `PostgreSQLContainer` bean annotated with
  `@ServiceConnection`; Spring Boot points the data source, Flyway and JPA at it.
- `support/PostgresIntegrationTest` is a meta-annotation (`@SpringBootTest`, `@AutoConfigureMockMvc`,
  the container configuration). All ITs use it, so they share one Spring context and one container.
- `AbstractPortfolioApiTest` holds the REST API scenarios. `PortfolioApiIntegrationTest` runs them
  on H2 and `PortfolioApiPostgresIT` on PostgreSQL.
- `AbstractPriceApiTest` holds the price endpoint scenarios, run by `PriceApiIntegrationTest`
  (H2) and `PriceApiPostgresIT` (PostgreSQL).
- `TransactionPersistencePostgresIT` covers what H2 cannot prove: migrations applied on the real
  engine, `NUMERIC(19, 6)` precision, ordering, check constraints and foreign keys.
- `PricePersistencePostgresIT` does the same for prices: one price per symbol and day, positive
  prices, and the correlated "latest price per symbol" query.
- `PositionCalculatorTest` and `PositionValuatorTest` unit test the financial rules.

Tests create their own portfolios with random ids instead of cleaning tables, so they stay
independent while sharing a database. Prices are global, so price tests use random symbols.

See [ADR 0002](adr/0002-test-against-real-postgresql-with-testcontainers.md) for the reasoning.
