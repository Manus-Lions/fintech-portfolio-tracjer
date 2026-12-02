import { calculatePositions, InsufficientQuantityError, Trade } from './position-calculator';

let sequence = 0;
const trade = (
  symbol: string,
  type: 'BUY' | 'SELL',
  quantity: number,
  price: number,
  fee: number,
  tradeDate: string,
): Trade => ({ symbol, type, quantity, price, fee, tradeDate, sequence: sequence++ });

describe('calculatePositions', () => {
  it('accumulates quantity and cost including fees', () => {
    const [aapl] = calculatePositions([
      trade('AAPL', 'BUY', 10, 100, 5, '2026-01-10'),
      trade('AAPL', 'BUY', 10, 110, 5, '2026-01-20'),
    ]);

    expect(aapl.quantity).toBe(20);
    expect(aapl.costBasis).toBe(2110);
    expect(aapl.averageCost).toBe(105.5);
  });

  it('realizes P&L against the average cost, like the backend', () => {
    const [aapl] = calculatePositions([
      trade('AAPL', 'BUY', 10, 100, 5, '2026-01-10'),
      trade('AAPL', 'BUY', 10, 110, 5, '2026-01-20'),
      trade('AAPL', 'SELL', 5, 120, 5, '2026-02-01'),
    ]);

    expect(aapl.realizedPnl).toBe(67.5);
    expect(aapl.quantity).toBe(15);
    expect(aapl.costBasis).toBe(1582.5);
  });

  it('closes a position with no residual cost', () => {
    const [msft] = calculatePositions([
      trade('MSFT', 'BUY', 3, 100, 1, '2026-01-10'),
      trade('MSFT', 'SELL', 3, 90, 1, '2026-01-11'),
    ]);

    expect(msft.closed).toBe(true);
    expect(msft.costBasis).toBe(0);
    expect(msft.realizedPnl).toBe(-32);
  });

  it('replays trades chronologically and rejects overselling', () => {
    expect(() =>
      calculatePositions([
        trade('ENI', 'BUY', 10, 12, 0, '2026-02-01'),
        trade('ENI', 'SELL', 5, 15, 0, '2026-01-15'),
      ]),
    ).toThrow(InsufficientQuantityError);
  });

  it('sorts positions by symbol', () => {
    const positions = calculatePositions([
      trade('MSFT', 'BUY', 1, 300, 0, '2026-01-10'),
      trade('AAPL', 'BUY', 2, 150, 0, '2026-01-10'),
    ]);

    expect(positions.map((p) => p.symbol)).toEqual(['AAPL', 'MSFT']);
  });
});
