# Architecture

## Overview

The backend is a single Spring Boot application organised **by feature** rather than by
technical layer. Each feature package contains its own entity, repository, service,
controller and DTOs:

- `portfolio`: portfolios and their CRUD endpoints
- `transaction`: recording and listing trades, plus the positions endpoint
- `position`: the position-calculation logic
- `common`: exceptions and the global error handler

## Request flow

```
HTTP request
  -> Controller        validates input (Bean Validation), maps DTOs
  -> Service           transaction boundary, domain rules
  -> Repository (JPA)  persistence
  -> PostgreSQL        schema owned by Flyway
```

## Financial logic

`PositionCalculator` is a plain Java class with no Spring or database dependency. It receives
the full trade history and replays it chronologically (trade date, then the time the trade was
recorded) using the **weighted average cost** method:

- BUY: `costBasis += quantity * price + fee`
- SELL: `realizedPnl += quantity * price - fee - quantity * averageCost` and
  `costBasis -= quantity * averageCost`
- a fully closed position has zero residual cost, whatever the rounding

Amounts use `BigDecimal`: 10 decimals internally, 6 decimals (half-even rounding) in output.

Keeping this logic pure makes it easy to test exhaustively and to swap in other methods
later (FIFO is on the roadmap).

## Consistency rule

Before saving a trade, the service replays the existing history plus the new trade. If at any
point a sell exceeds the quantity held, the trade is rejected with HTTP 422. This also covers
back-dated sells.

## Persistence

- Schema changes only through Flyway migrations (`ddl-auto=none`)
- Database-level checks mirror the API validation (positive quantity and price, non-negative fee)
- An index on `(portfolio_id, trade_date, recorded_at)` supports the chronological replay

## Error handling

All errors are returned as RFC 9457 problem details:

| Situation                 | Status |
|---------------------------|--------|
| Invalid input             | 400, with an `errors` map per field |
| Unknown portfolio         | 404    |
| Business rule violation   | 422    |

## Frontend

The Angular app (standalone components, signals, reactive forms) talks to the backend through
an abstract `PortfolioApi` class with two implementations:

- `HttpPortfolioApi` calls the REST API and maps problem-detail errors to an `ApiError`;
- `DemoPortfolioApi` is an in-browser backend used by the public demo: it applies the same
  validation and weighted average cost rules (through a TypeScript port of the calculator) and
  keeps each visitor's data in `localStorage`.

The implementation is chosen at build time through Angular environment files, so the pages do
not know which one they are using. Hash-based routing keeps deep links working on GitHub Pages.
