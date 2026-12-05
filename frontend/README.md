# Frontend (Angular)

Angular 22 single-page app for the portfolio tracker: portfolio list, positions with average
cost, realized P&L and (once a price is recorded) market value and unrealized P&L, trade and
price entry forms, and transaction history.

## Two modes

| Mode    | Command                                  | Data source |
|---------|------------------------------------------|-------------|
| API     | `npm start`                              | Spring Boot API on `localhost:8080` (proxied from `/api`) |
| Demo    | `npx ng serve --configuration demo`      | In-browser backend with sample data, saved in `localStorage` |

The demo mode is what runs on GitHub Pages: it applies the same rules as the backend
(validation, weighted average cost, no overselling, one price per symbol and day, valuation at
the latest price) through a second implementation of the
`PortfolioApi` abstraction, selected at build time.

## Structure

```
src/app/core/        models, PortfolioApi abstraction, HTTP and demo implementations,
                     position calculator and valuator (TypeScript ports of the backend logic)
src/app/pages/       portfolio list and portfolio detail pages (standalone components, signals)
src/environments/    build-time switch between API and demo mode
```

## Tests

```bash
npx ng test --watch=false
```

Unit tests cover the position calculator and valuator, the HTTP client's price endpoint and
error mapping, the demo backend's rules (including prices and migration of older saved demo
data) and the portfolio page (positions, valuation totals, recording a price, error display).

## Market prices

Prices are entered by hand in the **Record a price** form (or via the *Update* link on a
position). Market value and unrealized P&L totals only cover priced open positions; when some
open positions have no price yet, the page says how many are priced, so an unpriced position is
never shown as a loss.
