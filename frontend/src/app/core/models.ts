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
