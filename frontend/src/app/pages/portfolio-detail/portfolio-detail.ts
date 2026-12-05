import { CurrencyPipe, DatePipe, DecimalPipe, KeyValuePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';

import { Portfolio, Transaction, TransactionType, ValuedPosition } from '../../core/models';
import { ApiError, PortfolioApi } from '../../core/portfolio-api';
import { summarize } from '../../core/position-valuator';

type TradeField = 'symbol' | 'type' | 'quantity' | 'price' | 'fee' | 'tradeDate';
type PriceField = 'symbol' | 'price' | 'priceDate';

const today = (): string => new Date().toISOString().slice(0, 10);
const TICKER = /^[A-Za-z0-9.\-]{1,20}$/;

@Component({
  selector: 'app-portfolio-detail',
  imports: [ReactiveFormsModule, RouterLink, CurrencyPipe, DecimalPipe, DatePipe, KeyValuePipe],
  templateUrl: './portfolio-detail.html',
  styleUrl: './portfolio-detail.scss',
})
export class PortfolioDetailPage {
  private readonly api = inject(PortfolioApi);

  /** Bound from the route parameter. */
  readonly id = input.required<string>();

  protected readonly portfolio = signal<Portfolio | null>(null);
  protected readonly transactions = signal<Transaction[]>([]);
  protected readonly positions = signal<ValuedPosition[]>([]);
  protected readonly loadError = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly saveError = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});

  protected readonly priceSaving = signal(false);
  protected readonly priceError = signal<string | null>(null);
  protected readonly priceFieldErrors = signal<Record<string, string>>({});

  protected readonly summary = computed(() => summarize(this.positions()));
  /** Symbols suggested by the price form: the open positions. */
  protected readonly openSymbols = computed(() =>
    this.positions()
      .filter((p) => !p.closed)
      .map((p) => p.symbol),
  );

  private readonly formBuilder = inject(NonNullableFormBuilder);

  protected readonly form = this.formBuilder.group({
    symbol: ['', [Validators.required, Validators.pattern(TICKER)]],
    type: ['BUY' as TransactionType, Validators.required],
    quantity: [0, [Validators.required, Validators.min(0.000001)]],
    price: [0, [Validators.required, Validators.min(0.000001)]],
    fee: [0, [Validators.min(0)]],
    tradeDate: [today(), Validators.required],
  });

  protected readonly priceForm = this.formBuilder.group({
    symbol: ['', [Validators.required, Validators.pattern(TICKER)]],
    price: [0, [Validators.required, Validators.min(0.000001)]],
    priceDate: [today(), Validators.required],
  });

  constructor() {
    effect(() => this.load(this.id()));
  }

  protected record(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.saveError.set(null);
    this.fieldErrors.set({});
    this.api.recordTransaction(this.id(), this.form.getRawValue()).subscribe({
      next: () => {
        this.saving.set(false);
        this.form.patchValue({ symbol: '', quantity: 0, price: 0, fee: 0 });
        this.form.markAsUntouched();
        this.load(this.id());
      },
      error: (error: ApiError) => {
        this.saving.set(false);
        this.saveError.set(error.message);
        this.fieldErrors.set(error.fieldErrors);
      },
    });
  }

  protected recordPrice(): void {
    if (this.priceForm.invalid) {
      this.priceForm.markAllAsTouched();
      return;
    }
    this.priceSaving.set(true);
    this.priceError.set(null);
    this.priceFieldErrors.set({});
    this.api.recordPrice(this.priceForm.getRawValue()).subscribe({
      next: () => {
        this.priceSaving.set(false);
        this.priceForm.patchValue({ symbol: '', price: 0 });
        this.priceForm.markAsUntouched();
        this.load(this.id());
      },
      error: (error: ApiError) => {
        this.priceSaving.set(false);
        this.priceError.set(error.message);
        this.priceFieldErrors.set(error.fieldErrors);
      },
    });
  }

  /** Prefills the price form with a position's symbol and last price. */
  protected editPrice(position: ValuedPosition): void {
    this.priceForm.patchValue({
      symbol: position.symbol,
      price: position.lastPrice ?? position.averageCost,
      priceDate: today(),
    });
  }

  protected isInvalid(name: TradeField): boolean {
    const control = this.form.controls[name];
    return (control.touched && control.invalid) || !!this.fieldErrors()[name];
  }

  protected isPriceInvalid(name: PriceField): boolean {
    const control = this.priceForm.controls[name];
    return (control.touched && control.invalid) || !!this.priceFieldErrors()[name];
  }

  private load(id: string): void {
    forkJoin({
      portfolio: this.api.getPortfolio(id),
      transactions: this.api.listTransactions(id),
      positions: this.api.listPositions(id),
    }).subscribe({
      next: ({ portfolio, transactions, positions }) => {
        this.portfolio.set(portfolio);
        this.transactions.set(transactions);
        this.positions.set(positions);
        this.loadError.set(null);
      },
      error: (error: ApiError) => this.loadError.set(error.message),
    });
  }
}
