export type TransactionType = 'BUY' | 'SELL';

export interface Portfolio {
  id: string;
  name: string;
  baseCurrency: string;
  createdAt: string;
}

export interface Transaction {
  id: string;
  symbol: string;
  type: TransactionType;
  quantity: number;
  price: number;
  fee: number;
  tradeDate: string;
}

export interface Position {
  symbol: string;
  quantity: number;
  averageCost: number;
  costBasis: number;
  realizedPnl: number;
  closed: boolean;
}

/**
 * A position valued at the latest recorded market price, as returned by
 * `GET /api/portfolios/{id}/positions`.
 *
 * The valuation fields are `null` for an open position that was never priced, so "not priced"
 * stays distinct from "worth zero". A closed position is worth zero whatever its price.
 */
export interface ValuedPosition extends Position {
  lastPrice: number | null;
  priceDate: string | null;
  marketValue: number | null;
  unrealizedPnl: number | null;
  /** E.g. `12.3457` for 12.3457 %; `null` for a closed or unpriced position. */
  unrealizedPnlPercent: number | null;
}

/** Closing price of a symbol on a day. */
export interface Price {
  symbol: string;
  priceDate: string;
  price: number;
}

export interface CreatePortfolioRequest {
  name: string;
  baseCurrency: string;
}

export interface CreateTransactionRequest {
  symbol: string;
  type: TransactionType;
  quantity: number;
  price: number;
  fee?: number;
  tradeDate: string;
}

export interface RecordPriceRequest {
  symbol: string;
  price: number;
  priceDate: string;
}
