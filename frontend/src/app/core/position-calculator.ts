import { Position, TransactionType } from './models';

export interface Trade {
  symbol: string;
  type: TransactionType;
  quantity: number;
  price: number;
  fee: number;
  tradeDate: string;
  /** Tie-breaker for trades on the same date: insertion order. */
  sequence: number;
}

export class InsufficientQuantityError extends Error {
  constructor(symbol: string, date: string, requested: number, held: number) {
    super(`Cannot sell ${requested} ${symbol} on ${date}: only ${held} held at that date`);
    this.name = 'InsufficientQuantityError';
  }
}

/** Amounts are rounded to 6 decimals, like the backend, to avoid floating point noise. */
const round = (value: number): number => Math.round(value * 1e6) / 1e6;

/**
 * Weighted average cost, mirroring the backend `PositionCalculator`:
 * BUY adds quantity * price + fee to the cost basis; SELL removes quantity * averageCost and
 * realizes quantity * price - fee - quantity * averageCost. Trades are replayed chronologically.
 * Used by the in-browser demo backend.
 */
export function calculatePositions(trades: Trade[]): Position[] {
  const bySymbol = new Map<string, Trade[]>();
  for (const trade of trades) {
    bySymbol.set(trade.symbol, [...(bySymbol.get(trade.symbol) ?? []), trade]);
  }

  return [...bySymbol.keys()].sort().map((symbol) => {
    const ordered = [...bySymbol.get(symbol)!].sort(
      (a, b) => a.tradeDate.localeCompare(b.tradeDate) || a.sequence - b.sequence,
    );

    let quantity = 0;
    let costBasis = 0;
    let realizedPnl = 0;

    for (const trade of ordered) {
      const gross = trade.quantity * trade.price;
      if (trade.type === 'BUY') {
        quantity += trade.quantity;
        costBasis += gross + trade.fee;
      } else {
        if (trade.quantity > quantity + 1e-9) {
          throw new InsufficientQuantityError(symbol, trade.tradeDate, trade.quantity, round(quantity));
        }
        const averageCost = costBasis / quantity;
        const costOfUnitsSold = averageCost * trade.quantity;
        realizedPnl += gross - trade.fee - costOfUnitsSold;
        quantity = round(quantity - trade.quantity);
        costBasis = quantity === 0 ? 0 : costBasis - costOfUnitsSold;
      }
    }

    return {
      symbol,
      quantity: round(quantity),
      averageCost: quantity === 0 ? 0 : round(costBasis / quantity),
      costBasis: round(costBasis),
      realizedPnl: round(realizedPnl),
      closed: quantity === 0,
    };
  });
}
