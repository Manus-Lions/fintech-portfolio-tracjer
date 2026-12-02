import { DatePipe } from '@angular/common';
import { Component, inject, OnInit, signal } from '@angular/core';
import { NonNullableFormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { Portfolio } from '../../core/models';
import { ApiError, PortfolioApi } from '../../core/portfolio-api';

@Component({
  selector: 'app-portfolio-list',
  imports: [ReactiveFormsModule, RouterLink, DatePipe],
  templateUrl: './portfolio-list.html',
  styleUrl: './portfolio-list.scss',
})
export class PortfolioListPage implements OnInit {
  private readonly api = inject(PortfolioApi);
  private readonly router = inject(Router);

  protected readonly portfolios = signal<Portfolio[]>([]);
  protected readonly loading = signal(true);
  protected readonly loadError = signal<string | null>(null);
  protected readonly saving = signal(false);
  protected readonly saveError = signal<string | null>(null);

  protected readonly currencies = ['EUR', 'USD', 'GBP', 'CHF'];

  protected readonly form = inject(NonNullableFormBuilder).group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    baseCurrency: ['EUR', Validators.required],
  });

  ngOnInit(): void {
    this.api.listPortfolios().subscribe({
      next: (portfolios) => {
        this.portfolios.set(portfolios);
        this.loading.set(false);
      },
      error: (error: ApiError) => {
        this.loadError.set(error.message);
        this.loading.set(false);
      },
    });
  }

  protected create(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    this.saveError.set(null);
    this.api.createPortfolio(this.form.getRawValue()).subscribe({
      next: (portfolio) => this.router.navigate(['/portfolios', portfolio.id]),
      error: (error: ApiError) => {
        this.saveError.set(error.message);
        this.saving.set(false);
      },
    });
  }
}
