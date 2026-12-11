# Roadmap

- [x] Backend foundation: portfolios, transactions, positions with weighted average cost
- [x] Flyway schema, validation, problem-detail errors, OpenAPI docs
- [x] Unit and API integration tests, GitHub Actions CI
- [x] Integration tests against real PostgreSQL with Testcontainers
- [x] Market prices (backend): daily price snapshots per symbol, market value and unrealized P&L on positions
- [x] Market prices (frontend): price entry and unrealized P&L in the positions table, demo backend support
- Portfolio valuation over time and performance metrics, split into:
  - [x] Valuation history (backend): daily market value, net invested capital and cash flows
  - [x] Time-weighted return (backend) over a date range, built on the valuation history
  - [ ] Valuation history and performance in the frontend (chart and demo backend support)
- [ ] FIFO cost method, selectable per portfolio
- [ ] CSV import of broker statements
- [x] Angular frontend: portfolio list, trade entry form, positions and transactions tables
- [x] Live demo on GitHub Pages with an in-browser backend
- [ ] Frontend charts: allocation and realized P&L over time
- [ ] Authentication (JWT) and per-user portfolios
- [ ] Docker image and deployment
