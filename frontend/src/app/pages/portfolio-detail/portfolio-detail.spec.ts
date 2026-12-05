import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';

import { DemoPortfolioApi } from '../../core/demo-portfolio-api';
import { PortfolioApi } from '../../core/portfolio-api';
import { PortfolioDetailPage } from './portfolio-detail';

const wait = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms));

describe('PortfolioDetailPage', () => {
  beforeEach(async () => {
    localStorage.clear();
    await TestBed.configureTestingModule({
      imports: [PortfolioDetailPage],
      providers: [provideRouter([]), { provide: PortfolioApi, useClass: DemoPortfolioApi }],
    }).compileComponents();
  });

  async function render(id = 'demo-trading') {
    const fixture = TestBed.createComponent(PortfolioDetailPage);
    fixture.componentRef.setInput('id', id);
    await fixture.whenStable();
    await wait(250);
    await fixture.whenStable();
    return fixture;
  }

  it('shows the portfolio positions and transactions', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;

    expect(element.querySelector('h1')?.textContent).toContain('Tech stocks');
    const symbols = [...element.querySelectorAll('section:nth-of-type(2) tbody strong')].map(
      (cell) => cell.textContent,
    );
    expect(symbols).toEqual(['AAPL', 'MSFT', 'NVDA']);
    expect(element.textContent).toContain('closed');
  });

  it('shows the business rule error when selling more than held', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;
    const form = fixture.componentInstance['form'];

    form.setValue({
      symbol: 'MSFT',
      type: 'SELL',
      quantity: 100,
      price: 400,
      fee: 0,
      tradeDate: '2026-08-01',
    });
    element.querySelector('form')!.dispatchEvent(new Event('submit'));
    await wait(250);
    await fixture.whenStable();

    expect(element.querySelector('.error')?.textContent).toContain('Cannot sell 100 MSFT');
  });

  const stat = (element: HTMLElement, name: string) =>
    element.querySelector(`[data-stat="${name}"]`)?.textContent ?? '';

  it('values the open positions at their latest price', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;

    // AAPL: 6 held at 190.1 average, priced 214.5; MSFT: 5 held at 410.2, priced 398.
    expect(stat(element, 'market-value')).toContain('$3,277.00');
    expect(stat(element, 'unrealized-pnl')).toContain('$85.40');
    expect(stat(element, 'market-value')).not.toContain('priced');
  });

  it('says how many open positions are priced when some are not', async () => {
    const fixture = await render('demo-long-term');
    const element = fixture.nativeElement as HTMLElement;

    expect(stat(element, 'market-value')).toContain('2 of 3 open positions priced');
  });

  it('revalues the positions after recording a price', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;
    const msft = fixture.componentInstance['positions']().find((p) => p.symbol === 'MSFT')!;

    fixture.componentInstance['editPrice'](msft);
    expect(fixture.componentInstance['priceForm'].getRawValue().price).toBe(398);

    fixture.componentInstance['priceForm'].patchValue({ price: 420 });
    element.querySelectorAll('form')[1].dispatchEvent(new Event('submit'));
    await wait(500);
    await fixture.whenStable();

    expect(stat(element, 'market-value')).toContain('$3,387.00');
  });

  it('shows the field errors returned for an invalid price', async () => {
    const fixture = await render();
    const element = fixture.nativeElement as HTMLElement;

    fixture.componentInstance['priceForm'].setValue({
      symbol: 'AAPL',
      price: 10,
      priceDate: '2999-01-01',
    });
    element.querySelectorAll('form')[1].dispatchEvent(new Event('submit'));
    await wait(250);
    await fixture.whenStable();

    expect(element.textContent).toContain(
      'priceDate: must be a date in the past or in the present',
    );
  });
});
