import { Routes } from '@angular/router';
import { canManageNotices, confirmUnsavedChanges, isSignedIn } from './core/guards';

export const routes: Routes = [
  {
    path: 'connexion',
    title: 'Connexion',
    loadComponent: () => import('./auth/login-page').then((m) => m.LoginPage),
  },
  {
    path: '',
    canActivate: [isSignedIn],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'avis' },
      {
        path: 'avis',
        canActivate: [canManageNotices],
        children: [
          {
            path: '',
            title: 'Avis de recrutement',
            loadComponent: () => import('./notices/notice-list-page').then((m) => m.NoticeListPage),
          },
          {
            path: 'nouveau',
            title: 'Nouvel avis',
            canDeactivate: [confirmUnsavedChanges],
            loadComponent: () => import('./notices/notice-form-page').then((m) => m.NoticeFormPage),
          },
          {
            path: ':id',
            title: 'Avis',
            loadComponent: () =>
              import('./notices/notice-detail-page').then((m) => m.NoticeDetailPage),
          },
          {
            path: ':id/modifier',
            title: "Modifier l'avis",
            canDeactivate: [confirmUnsavedChanges],
            loadComponent: () => import('./notices/notice-form-page').then((m) => m.NoticeFormPage),
          },
        ],
      },
      {
        path: 'organismes',
        title: 'Organismes',
        canActivate: [canManageNotices],
        loadComponent: () =>
          import('./references/organization-list-page').then((m) => m.OrganizationListPage),
      },
      {
        path: 'sources',
        title: 'Sources',
        canActivate: [canManageNotices],
        loadComponent: () => import('./references/source-list-page').then((m) => m.SourceListPage),
      },
      {
        path: 'acces-refuse',
        title: 'Accès refusé',
        loadComponent: () => import('./layout/access-denied-page').then((m) => m.AccessDeniedPage),
      },
      {
        path: '**',
        title: 'Page introuvable',
        loadComponent: () => import('./layout/not-found-page').then((m) => m.NotFoundPage),
      },
    ],
  },
];
