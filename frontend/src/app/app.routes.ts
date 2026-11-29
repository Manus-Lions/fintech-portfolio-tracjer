import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    title: 'Portfolios',
    loadComponent: () =>
      import('./pages/portfolio-list/portfolio-list').then((m) => m.PortfolioListPage),
  },
  {
    path: 'portfolios/:id',
    title: 'Portfolio',
    loadComponent: () =>
      import('./pages/portfolio-detail/portfolio-detail').then((m) => m.PortfolioDetailPage),
  },
  { path: '**', redirectTo: '' },
];
