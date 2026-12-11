# Architecture

## Overview

The backend is a single Spring Boot application organised **by feature** rather than by
technical layer. Each feature package contains its own entity, repository, service,
controller and DTOs:

- `portfolio`: portfolios and their CRUD endpoints
- `transaction`: recording and listing trades, plus the positions endpoint
- `position`: the position-calculation and valuation logic
- `price`: daily price snapshots per symbol and their endpoints
- `valuation`: the daily value of a portfolio over time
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

## Valuation

`PositionValuator` is pure as well. It takes the positions and the latest quote of each symbol
(price and date) and adds:

- `marketValue = quantity * lastPrice`
- `unrealizedPnl = marketValue - costBasis` (the cost basis already includes buy fees)
- `unrealizedPnlPercent = unrealizedPnl / costBasis * 100`, 4 decimals

An open position with no recorded price keeps `null` valuation fields and `priced = false`, so a
client can tell "not priced yet" from "worth zero". A closed position is worth zero.

Prices are **global per symbol and day** (one row per `(symbol, price_date)`), not per
portfolio, and are assumed to be in the same currency as the trades on that symbol. Recording a
price for a day that already has one replaces it (`201 Created` for a new day, `200 OK` for a
correction). The positions endpoint uses the most recent snapshot of each symbol, fetched with a
single query for all the symbols of the portfolio.

## Valuation history

`ValuationHistoryCalculator` (pure) turns the trade history and the recorded prices into one
point per calendar day of a range, each day valued after all of its trades:

- `marketValue`: sum of `quantity * price` over the open positions, where the price of a symbol is
  its most recent **observation** on or before the day. Recorded prices and trade prices are both
  observations, so a position is always priced (at worst at its last trade price) and the series
  has no gaps; on a day with both, the recorded price wins.
- `netInvested`: buy costs (fees included) minus sell proceeds (net of fees) up to the day. It can
  go negative once more has been taken out than was put in.
- `netCashFlow`: the same amount for the trades of that day only. Trades before the range count
  towards the starting holdings and `netInvested`, not towards the first day's cash flow.

Separating cash flows from value changes is what the time-weighted return needs (see below).
`GET /api/portfolios/{id}/valuations` defaults to the range from the first
trade to today (an injectable `Clock`); a range ending before it starts or longer than 3,660 days
is rejected with 400. Prices are fetched with one query for all the symbols, up to the range end.

## Performance

`PerformanceCalculator` (pure) measures a range from the close of the day before it to the close
of its last day, using the valuation history of those days. It chains daily returns into a
**time-weighted return** (TWR), which ignores the size and timing of cash flows and so measures the
investment choices rather than when money was added or withdrawn:

```
r   = (V - Vprev - CF) / (Vprev + max(CF, 0))      for each day
TWR = (1 + r1) * (1 + r2) * ... * (1 + rn) - 1
```

- A net **inflow** is capital at work from the start of its day: a buy marked at a different
  closing price, or its fee, moves the return of that very day. This also defines the return of the
  first buy, when the previous value is zero.
- A net **outflow** leaves at the end of its day: a sell above the previous close is a gain of that
  day.
- A day with no capital at work (nothing held, no inflow) has a zero return, so periods with an
  empty portfolio do not dilute the result. The one gain this leaves out of the TWR is a same-day
  round trip started from an empty portfolio; it still shows in the absolute `gain`.
- The TWR is **annualized** as `(1 + TWR) ^ (365 / days) - 1` only for ranges of at least 365
  days, since annualizing a shorter range would extrapolate a result that was not achieved.

The response also carries the start and end values, the net cash flow and the absolute
`gain = endValue - startValue - netCashFlow`. Percentages have 4 decimals, amounts 6.
`GET /api/portfolios/{id}/performance` shares the range defaults and checks of the valuation
history; an empty portfolio reports a zero performance for today.

## Consistency rule

Before saving a trade, the service replays the existing history plus the new trade. If at any
point a sell exceeds the quantity held, the trade is rejected with HTTP 422. This also covers
back-dated sells.

## Persistence

- Schema changes only through Flyway migrations (`ddl-auto=none`)
- Database-level checks mirror the API validation (positive quantity and price, non-negative fee)
- An index on `(portfolio_id, trade_date, recorded_at)` supports the chronological replay
- A unique constraint on `price_snapshot (symbol, price_date)` keeps one price per day and
  serves the latest-price lookup

## Error handling

All errors are returned as RFC 9457 problem details:

| Situation                 | Status |
|---------------------------|--------|
| Invalid input             | 400, with an `errors` map per field |
| Inconsistent parameters (e.g. date range) | 400 |
| Unknown portfolio         | 404    |
| Business rule violation   | 422    |

## Frontend

The Angular app (standalone components, signals, reactive forms) talks to the backend through
an abstract `PortfolioApi` class with two implementations:

- `HttpPortfolioApi` calls the REST API and maps problem-detail errors to an `ApiError`;
- `DemoPortfolioApi` is an in-browser backend used by the public demo: it applies the same
  validation, weighted average cost and valuation rules (through TypeScript ports of the
  calculator and valuator), keeps a price history with one price per symbol and day, and keeps
  each visitor's data in `localStorage`. Demo data saved before prices existed is completed with
  the sample prices on load.

The implementation is chosen at build time through Angular environment files, so the pages do
not know which one they are using. Hash-based routing keeps deep links working on GitHub Pages.

The portfolio page totals market value and unrealized P&L over the **priced** open positions
only (`summarize` in `position-valuator.ts`) and shows how many open positions are priced, so a
missing price is never displayed as a loss.
