import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, throwError } from 'rxjs';

import { environment } from '../../environments/environment';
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

@Injectable()
export class HttpPortfolioApi extends PortfolioApi {
  private readonly http = inject(HttpClient);
  private readonly base = `${environment.apiUrl}/portfolios`;
  private readonly prices = `${environment.apiUrl}/prices`;

  listPortfolios(): Observable<Portfolio[]> {
    return this.http.get<Portfolio[]>(this.base).pipe(catchError(toApiError));
  }

  getPortfolio(id: string): Observable<Portfolio> {
    return this.http.get<Portfolio>(`${this.base}/${id}`).pipe(catchError(toApiError));
  }

  createPortfolio(request: CreatePortfolioRequest): Observable<Portfolio> {
    return this.http.post<Portfolio>(this.base, request).pipe(catchError(toApiError));
  }

  listTransactions(portfolioId: string): Observable<Transaction[]> {
    return this.http
      .get<Transaction[]>(`${this.base}/${portfolioId}/transactions`)
      .pipe(catchError(toApiError));
  }

  recordTransaction(
    portfolioId: string,
    request: CreateTransactionRequest,
  ): Observable<Transaction> {
    return this.http
      .post<Transaction>(`${this.base}/${portfolioId}/transactions`, request)
      .pipe(catchError(toApiError));
  }

  listPositions(portfolioId: string): Observable<ValuedPosition[]> {
    return this.http
      .get<ValuedPosition[]>(`${this.base}/${portfolioId}/positions`)
      .pipe(catchError(toApiError));
  }

  recordPrice(request: RecordPriceRequest): Observable<Price> {
    return this.http.post<Price>(this.prices, request).pipe(catchError(toApiError));
  }
}

/** Maps the backend's problem-detail responses to ApiError. */
function toApiError(response: HttpErrorResponse): Observable<never> {
  const body = response.error ?? {};
  const message: string =
    body.detail ?? (response.status === 0 ? 'The API is not reachable' : response.message);
  return throwError(() => new ApiError(message, response.status, body.errors ?? {}));
}
