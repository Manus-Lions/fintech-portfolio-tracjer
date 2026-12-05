import { Observable } from 'rxjs';

import {
  CreatePortfolioRequest,
  CreateTransactionRequest,
  Portfolio,
  Price,
  RecordPriceRequest,
  Transaction,
  ValuedPosition,
} from './models';

/**
 * Data access used by the pages. Two implementations: the real REST API and an
 * in-browser demo backend, selected at build time (see app.config.ts).
 */
export abstract class PortfolioApi {
  abstract listPortfolios(): Observable<Portfolio[]>;
  abstract getPortfolio(id: string): Observable<Portfolio>;
  abstract createPortfolio(request: CreatePortfolioRequest): Observable<Portfolio>;
  abstract listTransactions(portfolioId: string): Observable<Transaction[]>;
  abstract recordTransaction(
    portfolioId: string,
    request: CreateTransactionRequest,
  ): Observable<Transaction>;
  /** Positions valued at the latest recorded price of each symbol. */
  abstract listPositions(portfolioId: string): Observable<ValuedPosition[]>;
  /** Records a closing price; recording again for the same symbol and day replaces it. */
  abstract recordPrice(request: RecordPriceRequest): Observable<Price>;
}

/** Error shape shared by both implementations, modelled on RFC 9457 problem details. */
export class ApiError extends Error {
  constructor(
    message: string,
    readonly status: number,
    readonly fieldErrors: Record<string, string> = {},
  ) {
    super(message);
    this.name = 'ApiError';
  }
}
