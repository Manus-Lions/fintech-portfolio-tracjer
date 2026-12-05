import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { firstValueFrom } from 'rxjs';

import { HttpPortfolioApi } from './http-portfolio-api';
import { ApiError } from './portfolio-api';

describe('HttpPortfolioApi', () => {
  let api: HttpPortfolioApi;
  let http: HttpTestingController;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [HttpPortfolioApi, provideHttpClient(), provideHttpClientTesting()],
    });
    api = TestBed.inject(HttpPortfolioApi);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('records a price with a POST to /api/prices', async () => {
    const request = { symbol: 'AAPL', price: 214.5, priceDate: '2026-11-27' };
    const recorded = firstValueFrom(api.recordPrice(request));

    const call = http.expectOne('/api/prices');
    expect(call.request.method).toBe('POST');
    expect(call.request.body).toEqual(request);
    call.flush(request, { status: 201, statusText: 'Created' });

    expect(await recorded).toEqual(request);
  });

  it('maps a problem-detail response to an ApiError with field errors', async () => {
    const recorded = firstValueFrom(
      api.recordPrice({ symbol: 'AAPL', price: 0, priceDate: '2026-11-27' }),
    ).catch((e: unknown) => e);

    http
      .expectOne('/api/prices')
      .flush(
        { detail: 'Request validation failed', errors: { price: 'must be greater than 0' } },
        { status: 400, statusText: 'Bad Request' },
      );

    const error = (await recorded) as ApiError;
    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(400);
    expect(error.fieldErrors).toEqual({ price: 'must be greater than 0' });
  });
});
