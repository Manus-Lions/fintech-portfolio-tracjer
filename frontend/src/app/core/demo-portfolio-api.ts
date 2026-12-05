import { Injectable } from '@angular/core';
import { defer, delay, Observable, of, throwError } from 'rxjs';

import {
  CreatePortfolioRequest,
  CreateTransactionRequest,
  Portfolio,
  Price,
  RecordPriceRequest,
  Transaction,
  ValuedPosition,
} from './models';
import { ApiError, PortfolioApi } from './portfolio-api';
import { calculatePositions, InsufficientQuantityError, Trade } from './position-calculator';
import { latestQuotes, valuePositions } from './position-valuator';

interface StoredTransaction extends Transaction {
  portfolioId: string;
  sequence: number;
}

interface DemoState {
  portfolios: Portfolio[];
  transactions: StoredTransaction[];
  prices: Price[];
}

const STORAGE_KEY = 'portfolio-tracker-demo-v1';
const LATENCY_MS = 150;

/**
 * In-browser backend for the public demo: same rules as the Spring Boot API (validation,
 * weighted average cost, no overselling, positions valued at the latest price), seeded with sample data and saved in localStorage
 * so each visitor can play with their own copy.
 */
@Injectable()
export class DemoPortfolioApi extends PortfolioApi {
  private state: DemoState = this.load();

  listPortfolios(): Observable<Portfolio[]> {
    return this.respond(() => [...this.state.portfolios]);
  }

  getPortfolio(id: string): Observable<Portfolio> {
    return this.respond(() => this.findPortfolio(id));
  }

  createPortfolio(request: CreatePortfolioRequest): Observable<Portfolio> {
    return this.respond(() => {
      const name = request.name?.trim() ?? '';
      const currency = request.baseCurrency?.trim().toUpperCase() ?? '';
      const errors: Record<string, string> = {};
      if (!name || name.length > 100) errors['name'] = 'must be between 1 and 100 characters';
      if (!/^[A-Z]{3}$/.test(currency)) errors['baseCurrency'] = 'must be an ISO 4217 code, e.g. EUR';
      if (Object.keys(errors).length) throw new ApiError('Request validation failed', 400, errors);

      const portfolio: Portfolio = {
        id: crypto.randomUUID(),
        name,
        baseCurrency: currency,
        createdAt: new Date().toISOString(),
      };
      this.state.portfolios.push(portfolio);
      this.save();
      return portfolio;
    });
  }

  listTransactions(portfolioId: string): Observable<Transaction[]> {
    return this.respond(() => {
      this.findPortfolio(portfolioId);
      return this.transactionsOf(portfolioId)
        .sort((a, b) => a.tradeDate.localeCompare(b.tradeDate) || a.sequence - b.sequence)
        .map(({ portfolioId: _, sequence: __, ...transaction }) => transaction);
    });
  }

  recordTransaction(portfolioId: string, request: CreateTransactionRequest): Observable<Transaction> {
    return this.respond(() => {
      this.findPortfolio(portfolioId);
      const symbol = request.symbol?.trim().toUpperCase() ?? '';
      const fee = request.fee ?? 0;
      const errors: Record<string, string> = {};
      if (!/^[A-Z0-9.\-]{1,20}$/.test(symbol)) errors['symbol'] = 'must be a ticker of up to 20 characters';
      if (!(request.quantity > 0)) errors['quantity'] = 'must be greater than 0';
      if (!(request.price > 0)) errors['price'] = 'must be greater than 0';
      if (!(fee >= 0)) errors['fee'] = 'must be greater than or equal to 0';
      if (!request.tradeDate || request.tradeDate > today()) errors['tradeDate'] = 'must be a date in the past or in the present';
      if (Object.keys(errors).length) throw new ApiError('Request validation failed', 400, errors);

      const transaction: StoredTransaction = {
        id: crypto.randomUUID(),
        portfolioId,
        symbol,
        type: request.type,
        quantity: request.quantity,
        price: request.price,
        fee,
        tradeDate: request.tradeDate,
        sequence: this.nextSequence(),
      };

      try {
        calculatePositions([...this.transactionsOf(portfolioId), transaction].map(toTrade));
      } catch (error) {
        if (error instanceof InsufficientQuantityError) throw new ApiError(error.message, 422);
        throw error;
      }

      this.state.transactions.push(transaction);
      this.save();
      const { portfolioId: _, sequence: __, ...created } = transaction;
      return created;
    });
  }

  listPositions(portfolioId: string): Observable<ValuedPosition[]> {
    return this.respond(() => {
      this.findPortfolio(portfolioId);
      const positions = calculatePositions(this.transactionsOf(portfolioId).map(toTrade));
      return valuePositions(positions, latestQuotes(this.state.prices));
    });
  }

  recordPrice(request: RecordPriceRequest): Observable<Price> {
    return this.respond(() => {
      const symbol = request.symbol?.trim().toUpperCase() ?? '';
      const errors: Record<string, string> = {};
      if (!/^[A-Z0-9.\-]{1,20}$/.test(symbol)) errors['symbol'] = 'must be a ticker of up to 20 characters';
      if (!(request.price > 0)) errors['price'] = 'must be greater than 0';
      if (!request.priceDate || request.priceDate > today()) errors['priceDate'] = 'must be a date in the past or in the present';
      if (Object.keys(errors).length) throw new ApiError('Request validation failed', 400, errors);

      // One price per symbol and day: recording again replaces it, like the backend.
      const price: Price = { symbol, priceDate: request.priceDate, price: request.price };
      this.state.prices = [
        ...this.state.prices.filter((p) => p.symbol !== symbol || p.priceDate !== price.priceDate),
        price,
      ];
      this.save();
      return price;
    });
  }

  /** Clears the visitor's changes and restores the sample data. */
  reset(): void {
    this.state = seed();
    this.save();
  }

  private respond<T>(work: () => T): Observable<T> {
    return defer(() => {
      try {
        return of(work());
      } catch (error) {
        return throwError(() => error);
      }
    }).pipe(delay(LATENCY_MS));
  }

  private findPortfolio(id: string): Portfolio {
    const portfolio = this.state.portfolios.find((p) => p.id === id);
    if (!portfolio) throw new ApiError(`Portfolio ${id} not found`, 404);
    return portfolio;
  }

  private transactionsOf(portfolioId: string): StoredTransaction[] {
    return this.state.transactions.filter((t) => t.portfolioId === portfolioId);
  }

  private nextSequence(): number {
    return Math.max(0, ...this.state.transactions.map((t) => t.sequence)) + 1;
  }

  private load(): DemoState {
    try {
      const saved = localStorage.getItem(STORAGE_KEY);
      if (saved) {
        const state = JSON.parse(saved) as Partial<DemoState>;
        // Data saved before market prices existed has no prices: add the sample ones.
        return { portfolios: [], transactions: [], prices: seed().prices, ...state } as DemoState;
      }
    } catch {
      // Storage unavailable or corrupted: fall back to the sample data.
    }
    return seed();
  }

  private save(): void {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(this.state));
    } catch {
      // Storage unavailable (private mode, quota): the demo keeps working in memory.
    }
  }
}

function toTrade(t: StoredTransaction): Trade {
  return {
    symbol: t.symbol,
    type: t.type,
    quantity: t.quantity,
    price: t.price,
    fee: t.fee,
    tradeDate: t.tradeDate,
    sequence: t.sequence,
  };
}

function today(): string {
  return new Date().toISOString().slice(0, 10);
}

/** Sample data for the demo. Prices are illustrative, not market data. */
function seed(): DemoState {
  const longTerm = 'demo-long-term';
  const trading = 'demo-trading';
  let sequence = 0;
  const trade = (
    portfolioId: string,
    symbol: string,
    type: 'BUY' | 'SELL',
    quantity: number,
    price: number,
    fee: number,
    tradeDate: string,
  ): StoredTransaction => ({
    id: `demo-${++sequence}`,
    portfolioId,
    symbol,
    type,
    quantity,
    price,
    fee,
    tradeDate,
    sequence,
  });

  return {
    portfolios: [
      { id: longTerm, name: 'Long-term ETF portfolio', baseCurrency: 'EUR', createdAt: '2026-01-02T09:00:00Z' },
      { id: trading, name: 'Tech stocks', baseCurrency: 'USD', createdAt: '2026-02-10T09:00:00Z' },
    ],
    transactions: [
      trade(longTerm, 'VWCE', 'BUY', 20, 110, 2, '2026-01-15'),
      trade(longTerm, 'VWCE', 'BUY', 15, 116, 2, '2026-03-16'),
      trade(longTerm, 'AGGH', 'BUY', 40, 5.2, 2, '2026-01-15'),
      trade(longTerm, 'VWCE', 'SELL', 10, 124, 2, '2026-06-10'),
      trade(longTerm, 'EIMI', 'BUY', 30, 31.5, 2, '2026-04-01'),
      trade(trading, 'AAPL', 'BUY', 10, 190, 1, '2026-02-12'),
      trade(trading, 'MSFT', 'BUY', 5, 410, 1, '2026-02-12'),
      trade(trading, 'AAPL', 'SELL', 4, 205, 1, '2026-05-20'),
      trade(trading, 'NVDA', 'BUY', 8, 120, 1, '2026-03-03'),
      trade(trading, 'NVDA', 'SELL', 8, 112, 1, '2026-07-01'),
    ],
    // EIMI is left unpriced on purpose, to show how unpriced positions are displayed.
    prices: [
      { symbol: 'VWCE', priceDate: '2026-10-30', price: 127.4 },
      { symbol: 'VWCE', priceDate: '2026-11-27', price: 131.2 },
      { symbol: 'AGGH', priceDate: '2026-11-27', price: 5.08 },
      { symbol: 'AAPL', priceDate: '2026-11-27', price: 214.5 },
      { symbol: 'MSFT', priceDate: '2026-11-27', price: 398 },
      { symbol: 'NVDA', priceDate: '2026-11-27', price: 131 },
    ],
  };
}
