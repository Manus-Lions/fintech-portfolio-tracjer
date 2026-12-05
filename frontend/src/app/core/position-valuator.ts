import { Position, Price, ValuedPosition } from './models';

const round = (value: number, decimals: number): number => {
  const factor = 10 ** decimals;
  return Math.round(value * factor) / factor;
};

/** Amounts are rounded to 6 decimals and percentages to 4, like the backend. */
const AMOUNT_DECIMALS = 6;
const PERCENT_DECIMALS = 4;

/**
 * The latest price of each symbol: for every symbol, the price with the most recent date.
 * Used by the in-browser demo backend, which stores the whole price history.
 */
export function latestQuotes(prices: readonly Price[]): Map<string, Price> {
  const latest = new Map<string, Price>();
  for (const price of prices) {
    const current = latest.get(price.symbol);
    if (!current || price.priceDate > current.priceDate) {
      latest.set(price.symbol, price);
    }
  }
  return latest;
}

/**
 * Values positions at their latest price, mirroring the backend `PositionValuator`:
 * - an open position with a quote is worth `quantity * price`, and its unrealized P&L is that
 *   market value minus the cost basis (which already includes buy fees);
 * - an open position without a quote is left unvalued (valuation fields `null`);
 * - a closed position is worth zero and has no unrealized P&L, whatever the quote.
 */
export function valuePositions(
  positions: readonly Position[],
  quotes: ReadonlyMap<string, Price>,
): ValuedPosition[] {
  return positions.map((position) => {
    const quote = quotes.get(position.symbol);
    const lastPrice = quote?.price ?? null;
    const priceDate = quote?.priceDate ?? null;

    if (position.closed) {
      return {
        ...position,
        lastPrice,
        priceDate,
        marketValue: 0,
        unrealizedPnl: 0,
        unrealizedPnlPercent: null,
      };
    }
    if (!quote) {
      return {
        ...position,
        lastPrice,
        priceDate,
        marketValue: null,
        unrealizedPnl: null,
        unrealizedPnlPercent: null,
      };
    }

    const marketValue = position.quantity * quote.price;
    const unrealizedPnl = marketValue - position.costBasis;
    return {
      ...position,
      lastPrice,
      priceDate,
      marketValue: round(marketValue, AMOUNT_DECIMALS),
      unrealizedPnl: round(unrealizedPnl, AMOUNT_DECIMALS),
      // An open position always has a positive cost basis: quantities and prices are positive.
      unrealizedPnlPercent: round((unrealizedPnl / position.costBasis) * 100, PERCENT_DECIMALS),
    };
  });
}

/** Portfolio-level totals shown above the positions table. */
export interface PortfolioSummary {
  openPositions: number;
  /** Open positions with a recorded price. */
  pricedPositions: number;
  costBasis: number;
  realizedPnl: number;
  /** Market value of the priced open positions; `null` when none is priced. */
  marketValue: number | null;
  /** Unrealized P&L of the priced open positions; `null` when none is priced. */
  unrealizedPnl: number | null;
  /** Unrealized P&L over the cost basis of the priced positions only; `null` when none is priced. */
  unrealizedPnlPercent: number | null;
}

/**
 * Sums the positions of a portfolio. Market value and unrealized P&L only cover priced
 * positions, so an unpriced position never counts as a total loss.
 */
export function summarize(positions: readonly ValuedPosition[]): PortfolioSummary {
  const open = positions.filter((p) => !p.closed);
  const priced = open.filter((p) => p.marketValue !== null);
  const sum = (values: number[]) =>
    round(
      values.reduce((total, value) => total + value, 0),
      AMOUNT_DECIMALS,
    );

  const pricedCostBasis = sum(priced.map((p) => p.costBasis));
  const marketValue = priced.length ? sum(priced.map((p) => p.marketValue!)) : null;
  const unrealizedPnl = priced.length ? sum(priced.map((p) => p.unrealizedPnl!)) : null;

  return {
    openPositions: open.length,
    pricedPositions: priced.length,
    costBasis: sum(open.map((p) => p.costBasis)),
    realizedPnl: sum(positions.map((p) => p.realizedPnl)),
    marketValue,
    unrealizedPnl,
    unrealizedPnlPercent:
      unrealizedPnl === null
        ? null
        : round((unrealizedPnl / pricedCostBasis) * 100, PERCENT_DECIMALS),
  };
}
