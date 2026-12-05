import { firstValueFrom } from 'rxjs';

import { DemoPortfolioApi } from './demo-portfolio-api';
import { ApiError } from './portfolio-api';

describe('DemoPortfolioApi', () => {
  let api: DemoPortfolioApi;

  beforeEach(() => {
    localStorage.clear();
    api = new DemoPortfolioApi();
  });

  it('starts with sample portfolios', async () => {
    const portfolios = await firstValueFrom(api.listPortfolios());
    expect(portfolios.length).toBeGreaterThan(0);
  });

  it('creates a portfolio and records trades with positions computed', async () => {
    const portfolio = await firstValueFrom(api.createPortfolio({ name: 'Test', baseCurrency: 'eur' }));
    expect(portfolio.baseCurrency).toBe('EUR');

    await firstValueFrom(
      api.recordTransaction(portfolio.id, {
        symbol: 'aapl',
        type: 'BUY',
        quantity: 10,
        price: 100,
        fee: 5,
        tradeDate: '2026-01-10',
      }),
    );

    const [position] = await firstValueFrom(api.listPositions(portfolio.id));
    expect(position.symbol).toBe('AAPL');
    expect(position.averageCost).toBe(100.5);
  });

  it('rejects a sell larger than the quantity held with a 422', async () => {
    const portfolio = await firstValueFrom(api.createPortfolio({ name: 'Test', baseCurrency: 'EUR' }));

    const error = await firstValueFrom(
      api.recordTransaction(portfolio.id, {
        symbol: 'ENI',
        type: 'SELL',
        quantity: 1,
        price: 10,
        tradeDate: '2026-01-10',
      }),
    ).catch((e: unknown) => e);

    expect(error).toBeInstanceOf(ApiError);
    expect((error as ApiError).status).toBe(422);
  });

  it('returns field errors for invalid input', async () => {
    const error = await firstValueFrom(api.createPortfolio({ name: '', baseCurrency: 'EURO' })).catch(
      (e: unknown) => e,
    );

    expect((error as ApiError).status).toBe(400);
    expect(Object.keys((error as ApiError).fieldErrors)).toEqual(['name', 'baseCurrency']);
  });

  describe('market prices', () => {
    async function portfolioWithTrade(): Promise<string> {
      const portfolio = await firstValueFrom(api.createPortfolio({ name: 'Test', baseCurrency: 'EUR' }));
      await firstValueFrom(
        api.recordTransaction(portfolio.id, {
          symbol: 'ENI',
          type: 'BUY',
          quantity: 10,
          price: 14,
          fee: 2,
          tradeDate: '2026-01-10',
        }),
      );
      return portfolio.id;
    }

    it('leaves a position unvalued until a price is recorded', async () => {
      const id = await portfolioWithTrade();

      const [position] = await firstValueFrom(api.listPositions(id));

      expect(position.marketValue).toBeNull();
      expect(position.unrealizedPnl).toBeNull();
    });

    it('values positions at the latest recorded price', async () => {
      const id = await portfolioWithTrade();
      await firstValueFrom(api.recordPrice({ symbol: 'eni', price: 16, priceDate: '2026-02-01' }));
      await firstValueFrom(api.recordPrice({ symbol: 'ENI', price: 15, priceDate: '2026-01-20' }));

      const [position] = await firstValueFrom(api.listPositions(id));

      expect(position.lastPrice).toBe(16);
      expect(position.priceDate).toBe('2026-02-01');
      expect(position.marketValue).toBe(160);
      expect(position.unrealizedPnl).toBe(18);
    });

    it('replaces the price recorded for the same symbol and day', async () => {
      const id = await portfolioWithTrade();
      await firstValueFrom(api.recordPrice({ symbol: 'ENI', price: 16, priceDate: '2026-02-01' }));
      const corrected = await firstValueFrom(
        api.recordPrice({ symbol: 'ENI', price: 13, priceDate: '2026-02-01' }),
      );

      const [position] = await firstValueFrom(api.listPositions(id));

      expect(corrected).toEqual({ symbol: 'ENI', priceDate: '2026-02-01', price: 13 });
      expect(position.lastPrice).toBe(13);
      expect(position.unrealizedPnl).toBe(-12);
    });

    it('rejects invalid prices with field errors', async () => {
      const error = await firstValueFrom(
        api.recordPrice({ symbol: 'not a ticker', price: 0, priceDate: '2999-01-01' }),
      ).catch((e: unknown) => e);

      expect((error as ApiError).status).toBe(400);
      expect(Object.keys((error as ApiError).fieldErrors)).toEqual(['symbol', 'price', 'priceDate']);
    });

    it('adds the sample prices to demo data saved before prices existed', async () => {
      localStorage.setItem(
        'portfolio-tracker-demo-v1',
        JSON.stringify({
          portfolios: [{ id: 'p1', name: 'Old', baseCurrency: 'EUR', createdAt: '2026-01-01T00:00:00Z' }],
          transactions: [
            {
              id: 't1',
              portfolioId: 'p1',
              symbol: 'AAPL',
              type: 'BUY',
              quantity: 1,
              price: 200,
              fee: 0,
              tradeDate: '2026-01-02',
              sequence: 1,
            },
          ],
        }),
      );

      const [position] = await firstValueFrom(new DemoPortfolioApi().listPositions('p1'));

      expect(position.symbol).toBe('AAPL');
      expect(position.marketValue).not.toBeNull();
    });
  });
});
