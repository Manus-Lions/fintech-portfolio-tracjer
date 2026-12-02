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

  async function render() {
    const fixture = TestBed.createComponent(PortfolioDetailPage);
    fixture.componentRef.setInput('id', 'demo-trading');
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
});
