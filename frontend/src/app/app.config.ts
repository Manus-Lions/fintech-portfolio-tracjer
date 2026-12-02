import { provideHttpClient, withFetch } from '@angular/common/http';
import { ApplicationConfig, provideBrowserGlobalErrorListeners } from '@angular/core';
import { provideRouter, withComponentInputBinding, withHashLocation } from '@angular/router';

import { environment } from '../environments/environment';
import { DemoPortfolioApi } from './core/demo-portfolio-api';
import { HttpPortfolioApi } from './core/http-portfolio-api';
import { PortfolioApi } from './core/portfolio-api';
import { routes } from './app.routes';

export const appConfig: ApplicationConfig = {
  providers: [
    provideBrowserGlobalErrorListeners(),
    // Hash URLs keep deep links working on static hosting such as GitHub Pages.
    provideRouter(routes, withComponentInputBinding(), withHashLocation()),
    provideHttpClient(withFetch()),
    environment.demo
      ? { provide: PortfolioApi, useClass: DemoPortfolioApi }
      : { provide: PortfolioApi, useClass: HttpPortfolioApi },
  ],
};
