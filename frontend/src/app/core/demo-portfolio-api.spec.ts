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
});
