# ADR 0001: Feature packages and pure domain logic

- Status: accepted
- Date: 2026-11-29

## Context

The application will grow to include market prices, valuations, multiple cost methods and a
frontend. The financial calculations are the part where bugs are most expensive.

## Decision

- Organise the backend by feature (`portfolio`, `transaction`, `position`) instead of by layer.
- Keep the position calculation in a pure class with no framework dependencies, receiving an
  immutable list of trades.
- Recompute positions from the full trade history instead of storing running totals.

## Consequences

- Financial rules are unit tested without starting Spring or a database.
- Positions are always consistent with the transactions; there is no derived state to repair.
- Recomputing on every read is fine for personal portfolios (hundreds or thousands of trades).
  If it becomes a bottleneck, snapshots can be added later without changing the API.
