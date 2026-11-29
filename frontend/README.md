# Frontend (Angular)

Angular 22 single-page app for the portfolio tracker: portfolio list, positions with average
cost and realized P&L, trade entry form and transaction history.

## Two modes

| Mode    | Command                                  | Data source |
|---------|------------------------------------------|-------------|
| API     | `npm start`                              | Spring Boot API on `localhost:8080` (proxied from `/api`) |
| Demo    | `npx ng serve --configuration demo`      | In-browser backend with sample data, saved in `localStorage` |

The demo mode is what runs on GitHub Pages: it applies the same rules as the backend
(validation, weighted average cost, no overselling) through a second implementation of the
`PortfolioApi` abstraction, selected at build time.

## Structure

```
src/app/core/        models, PortfolioApi abstraction, HTTP and demo implementations,
                     position calculator (TypeScript port of the backend logic)
src/app/pages/       portfolio list and portfolio detail pages (standalone components, signals)
src/environments/    build-time switch between API and demo mode
```

## Tests

```bash
npx ng test --watch=false
```

Unit tests cover the position calculator, the demo backend's rules and the main page
(rendering positions and showing a business-rule error).
