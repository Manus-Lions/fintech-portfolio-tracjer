import { CurrencyPipe, DatePipe, DecimalPipe, KeyValuePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';

import { Portfolio, Position, Transaction, TransactionType } from '../../core/models';
import { ApiError, PortfolioApi } from '../../core/portfolio-api';

type TradeField = 'symbol' | 'type' | 'quantity' | 'price' | 'fee' | 'tradeDate';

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
  protected readonly positions = signal<Position[]>([]);
  protected readonly loadError = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly saveError = signal<string | null>(null);
  protected readonly fieldErrors = signal<Record<string, string>>({});

  protected readonly openPositions = computed(() => this.positions().filter((p) => !p.closed));
  protected readonly totalCostBasis = computed(() =>
    this.openPositions().reduce((sum, p) => sum + p.costBasis, 0),
  );
  protected readonly totalRealizedPnl = computed(() =>
    this.positions().reduce((sum, p) => sum + p.realizedPnl, 0),
  );

  protected readonly form = inject(NonNullableFormBuilder).group({
    symbol: ['', [Validators.required, Validators.pattern(/^[A-Za-z0-9.\-]{1,20}$/)]],
    type: ['BUY' as TransactionType, Validators.required],
    quantity: [0, [Validators.required, Validators.min(0.000001)]],
    price: [0, [Validators.required, Validators.min(0.000001)]],
    fee: [0, [Validators.min(0)]],
    tradeDate: [new Date().toISOString().slice(0, 10), Validators.required],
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

  protected isInvalid(name: TradeField): boolean {
    const control = this.form.controls[name];
    return (control.touched && control.invalid) || !!this.fieldErrors()[name];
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
