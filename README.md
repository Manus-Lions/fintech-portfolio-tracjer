# Fintech Portfolio Tracker

A full-stack application for tracking investment portfolios: record buy and sell trades,
see current positions, average cost and realized profit and loss.

Built as a portfolio project to show how I structure a production-style codebase:
a layered **Java 21 / Spring Boot** REST API with database migrations, validation,
consistent error responses and automated tests, and an **Angular** frontend.

**Live demo: [manus-lions.github.io/fintech-portfolio-tracjer](https://manus-lions.github.io/fintech-portfolio-tracjer/)**
(runs entirely in your browser with sample data, so you can create portfolios and record trades).

[![CI](https://github.com/Manus-Lions/fintech-portfolio-tracjer/actions/workflows/ci.yml/badge.svg)](https://github.com/Manus-Lions/fintech-portfolio-tracjer/actions/workflows/ci.yml)

## Features

- Portfolios with a base currency
- Buy and sell transactions with quantity, price, fees and trade date
- Positions computed with the **weighted average cost** method: quantity held, average cost,
  cost basis and realized P&L
- Daily market prices per symbol, with **market value and unrealized P&L** (absolute and
  percent) on every position, valued at the latest recorded price
- **Valuation history**: the daily value of a portfolio over any date range, with net invested
  capital and cash flows
- **Performance**: time-weighted return over any date range (annualized from one year), with the
  absolute gain and the net cash flow
- Consistency checks on the whole trade history: a sell (even back-dated) can never exceed the
  quantity held at that date
- Validation errors and business-rule violations returned as RFC 9457 problem details
- OpenAPI documentation and Swagger UI

## Tech stack

| Layer      | Technology                                                       |
|------------|------------------------------------------------------------------|
| Backend    | Java 21, Spring Boot 3.5, Spring Web, Spring Data JPA, Bean Validation |
| Database   | PostgreSQL 17, Flyway migrations; tests on Testcontainers PostgreSQL and H2 ([testing](docs/TESTING.md)) |
| API docs   | springdoc-openapi (Swagger UI)                                    |
| Tests      | JUnit 5, AssertJ, Spring MockMvc                                  |
| CI         | GitHub Actions                                                    |
| Frontend   | Angular 22 (standalone components, signals, reactive forms), Vitest |

## Getting started

Requirements: Java 21, Maven 3.9+, Docker.

```bash
# 1. Start PostgreSQL
docker compose up -d

# 2. Run the API (Flyway creates the schema on startup)
cd backend
mvn spring-boot:run
```

The API is available at `http://localhost:8080`, Swagger UI at
`http://localhost:8080/swagger-ui.html`.

Run the frontend against the API (in a second terminal):

```bash
cd frontend
npm ci
npm start          # http://localhost:4200, /api is proxied to the Spring Boot API
```

Or try the frontend alone, with the in-browser demo backend:

```bash
cd frontend
npx ng serve --configuration demo
```

Run the tests:

```bash
cd backend && mvn verify                       # API: unit + integration tests on H2
cd frontend && npx ng test --watch=false       # frontend: Vitest unit and component tests
```

## API overview

| Method | Path                                          | Description                    |
|--------|-----------------------------------------------|--------------------------------|
| POST   | `/api/portfolios`                             | Create a portfolio             |
| GET    | `/api/portfolios`                             | List portfolios                |
| GET    | `/api/portfolios/{id}`                        | Get a portfolio                |
| POST   | `/api/portfolios/{id}/transactions`           | Record a buy or sell           |
| GET    | `/api/portfolios/{id}/transactions`           | List transactions              |
| GET    | `/api/portfolios/{id}/positions`              | Positions, realized and unrealized P&L |
| GET    | `/api/portfolios/{id}/valuations?from=&to=`   | Daily value, net invested capital and cash flows |
| GET    | `/api/portfolios/{id}/performance?from=&to=`  | Time-weighted return, gain and net cash flow |
| POST   | `/api/prices`                                 | Record (or correct) a symbol's price for a day |
| GET    | `/api/prices/{symbol}`                        | Price history, most recent first |

Example:

```bash
curl -X POST localhost:8080/api/portfolios \
  -H 'Content-Type: application/json' \
  -d '{"name": "Long term", "baseCurrency": "EUR"}'

curl -X POST localhost:8080/api/portfolios/<id>/transactions \
  -H 'Content-Type: application/json' \
  -d '{"symbol": "AAPL", "type": "BUY", "quantity": 10, "price": 100, "fee": 5, "tradeDate": "2026-01-10"}'

curl -X POST localhost:8080/api/prices \
  -H 'Content-Type: application/json' \
  -d '{"symbol": "AAPL", "price": 120, "priceDate": "2026-03-31"}'

curl localhost:8080/api/portfolios/<id>/positions   # marketValue 1200, unrealizedPnl 195

curl 'localhost:8080/api/portfolios/<id>/valuations?from=2026-03-30&to=2026-03-31'
# [{"date":"2026-03-30","marketValue":1000,"netInvested":1005,"netCashFlow":0}, {"date":"2026-03-31","marketValue":1200,...}]

curl 'localhost:8080/api/portfolios/<id>/performance?to=2026-03-31'
# {"from":"2026-01-10","to":"2026-03-31","startValue":0,"endValue":1200,"netCashFlow":1005,"gain":195,
#  "timeWeightedReturnPercent":19.4030,"annualizedReturnPercent":null}
```

## Project structure

```
backend/                 Spring Boot REST API
  src/main/java/.../portfolio    portfolios (entity, service, controller)
  src/main/java/.../transaction  trades and their REST endpoints
  src/main/java/.../position     pure position-calculation and valuation logic
  src/main/java/.../price        daily price snapshots and their REST endpoints
  src/main/java/.../common       shared exceptions and error handling
  src/main/resources/db/migration Flyway SQL migrations
frontend/                Angular app (see frontend/README.md)
  src/app/core            API abstraction, HTTP and demo implementations, calculator, valuator
  src/app/pages           portfolio list and detail pages
docs/                    architecture notes, decisions (ADRs) and roadmap
```

More details in [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

## How this project is built

I develop with AI coding agents under my direct supervision: I define the design and the
rules, review every change and keep it covered by tests. Each step lands as a pull request
with a description of what changed and why.

## License

MIT
