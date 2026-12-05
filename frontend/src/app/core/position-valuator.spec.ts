import { Position, Price, ValuedPosition } from './models';
import { latestQuotes, summarize, valuePositions } from './position-valuator';

const position = (overrides: Partial<Position>): Position => ({
  symbol: 'AAPL',
  quantity: 10,
  averageCost: 100.5,
  costBasis: 1005,
  realizedPnl: 0,
  closed: false,
  ...overrides,
});

const price = (symbol: string, priceDate: string, value: number): Price => ({
  symbol,
  priceDate,
  price: value,
});

describe('latestQuotes', () => {
  it('keeps the most recent price of each symbol, whatever the input order', () => {
    const quotes = latestQuotes([
      price('AAPL', '2026-03-01', 110),
      price('AAPL', '2026-04-01', 120),
      price('MSFT', '2026-04-01', 400),
      price('AAPL', '2026-02-01', 105),
    ]);

    expect(quotes.get('AAPL')?.price).toBe(120);
    expect(quotes.get('MSFT')?.price).toBe(400);
    expect(quotes.size).toBe(2);
  });
});

describe('valuePositions', () => {
  it('values an open position at its latest price, fees included in the cost basis', () => {
    const [valued] = valuePositions(
      [position({})],
      latestQuotes([price('AAPL', '2026-04-01', 120)]),
    );

    expect(valued.lastPrice).toBe(120);
    expect(valued.priceDate).toBe('2026-04-01');
    expect(valued.marketValue).toBe(1200);
    expect(valued.unrealizedPnl).toBe(195);
    expect(valued.unrealizedPnlPercent).toBe(19.403);
  });

  it('reports a loss with negative unrealized P&L', () => {
    const [valued] = valuePositions(
      [position({})],
      latestQuotes([price('AAPL', '2026-04-01', 90)]),
    );

    expect(valued.unrealizedPnl).toBe(-105);
    expect(valued.unrealizedPnlPercent).toBe(-10.4478);
  });

  it('leaves an open position without a price unvalued', () => {
    const [valued] = valuePositions([position({})], new Map());

    expect(valued.lastPrice).toBeNull();
    expect(valued.marketValue).toBeNull();
    expect(valued.unrealizedPnl).toBeNull();
    expect(valued.unrealizedPnlPercent).toBeNull();
  });

  it('values a closed position at zero even when priced', () => {
    const closed = position({
      quantity: 0,
      averageCost: 0,
      costBasis: 0,
      realizedPnl: 50,
      closed: true,
    });

    const [valued] = valuePositions([closed], latestQuotes([price('AAPL', '2026-04-01', 120)]));

    expect(valued.lastPrice).toBe(120);
    expect(valued.marketValue).toBe(0);
    expect(valued.unrealizedPnl).toBe(0);
    expect(valued.unrealizedPnlPercent).toBeNull();
    expect(valued.realizedPnl).toBe(50);
  });

  it('rounds away floating point noise', () => {
    const [valued] = valuePositions(
      [position({ quantity: 3, costBasis: 0.3 })],
      latestQuotes([price('AAPL', '2026-04-01', 0.1)]),
    );

    expect(valued.marketValue).toBe(0.3);
    expect(valued.unrealizedPnl).toBe(0);
  });
});

describe('summarize', () => {
  const valued = (overrides: Partial<ValuedPosition>): ValuedPosition => ({
    ...position({}),
    lastPrice: null,
    priceDate: null,
    marketValue: null,
    unrealizedPnl: null,
    unrealizedPnlPercent: null,
    ...overrides,
  });

  it('totals only the priced open positions for market value and unrealized P&L', () => {
    const summary = summarize([
      valued({ symbol: 'AAPL', costBasis: 1000, marketValue: 1200, unrealizedPnl: 200 }),
      valued({ symbol: 'MSFT', costBasis: 1000, marketValue: 900, unrealizedPnl: -100 }),
      valued({ symbol: 'NVDA', costBasis: 500 }),
      valued({
        symbol: 'ENI',
        quantity: 0,
        costBasis: 0,
        realizedPnl: 30,
        closed: true,
        marketValue: 0,
        unrealizedPnl: 0,
      }),
    ]);

    expect(summary.openPositions).toBe(3);
    expect(summary.pricedPositions).toBe(2);
    expect(summary.costBasis).toBe(2500);
    expect(summary.realizedPnl).toBe(30);
    expect(summary.marketValue).toBe(2100);
    expect(summary.unrealizedPnl).toBe(100);
    expect(summary.unrealizedPnlPercent).toBe(5);
  });

  it('has no market value when no open position is priced', () => {
    const summary = summarize([valued({})]);

    expect(summary.marketValue).toBeNull();
    expect(summary.unrealizedPnl).toBeNull();
    expect(summary.unrealizedPnlPercent).toBeNull();
  });

  it('is empty for a portfolio without positions', () => {
    expect(summarize([])).toEqual({
      openPositions: 0,
      pricedPositions: 0,
      costBasis: 0,
      realizedPnl: 0,
      marketValue: null,
      unrealizedPnl: null,
      unrealizedPnlPercent: null,
    });
  });
});
