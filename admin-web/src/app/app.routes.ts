import { Routes } from '@angular/router';
import {
  canManageAccounts,
  canManageAdvertising,
  canManageNotices,
  canManagePremium,
  confirmUnsavedChanges,
  hasOwnPassword,
  isSignedIn,
} from './core/guards';

export const routes: Routes = [
  {
    path: 'connexion',
    title: 'Connexion',
    loadComponent: () => import('./auth/login-page').then((m) => m.LoginPage),
  },
  {
    path: '',
    canActivate: [isSignedIn],
    canActivateChild: [hasOwnPassword],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'tableau-de-bord' },
      {
        path: 'tableau-de-bord',
        title: 'Tableau de bord',
        loadComponent: () => import('./dashboard/dashboard-page').then((m) => m.DashboardPage),
      },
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
            path: ':id/traduction',
            title: "Traduire l'avis",
            canDeactivate: [confirmUnsavedChanges],
            loadComponent: () =>
              import('./notices/translation-form-page').then((m) => m.TranslationFormPage),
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
        path: 'signalements',
        title: 'Signalements',
        canActivate: [canManageNotices],
        loadComponent: () => import('./reports/report-list-page').then((m) => m.ReportListPage),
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
        title: 'Sources officielles',
        canActivate: [canManageNotices],
        loadComponent: () => import('./references/source-list-page').then((m) => m.SourceListPage),
      },
      {
        path: 'collecte',
        title: 'Collecte & Référentiels',
        canActivate: [canManageNotices],
        loadComponent: () => import('./collection/collection-page').then((m) => m.CollectionPage),
      },
      {
        path: 'collecte/import',
        title: 'Importer une liste d’offres',
        canActivate: [canManageNotices],
        loadComponent: () => import('./collection/import-page').then((m) => m.ImportPage),
      },
      {
        path: 'collecte/avis',
        title: 'Avis détectés',
        canActivate: [canManageNotices],
        loadComponent: () =>
          import('./collection/collected-notices-page').then((m) => m.CollectedNoticesPage),
      },
      {
        path: 'collecte/verification',
        title: 'Vérification',
        canActivate: [canManageNotices],
        loadComponent: () =>
          import('./collection/verification-page').then((m) => m.VerificationPage),
      },
      {
        path: 'doublons',
        title: 'Détection des doublons',
        canActivate: [canManageNotices],
        loadComponent: () => import('./collection/duplicates-page').then((m) => m.DuplicatesPage),
      },
      {
        path: 'categories',
        title: 'Catégories',
        canActivate: [canManageNotices],
        loadComponent: () =>
          import('./references/category-list-page').then((m) => m.CategoryListPage),
      },
      {
        path: 'secteurs',
        title: 'Secteurs d’activité',
        canActivate: [canManageNotices],
        loadComponent: () => import('./references/sector-list-page').then((m) => m.SectorListPage),
      },
      {
        path: 'campagnes',
        canActivate: [canManageAdvertising],
        children: [
          {
            path: '',
            title: 'Campagnes publicitaires',
            loadComponent: () =>
              import('./campaigns/campaign-list-page').then((m) => m.CampaignListPage),
          },
          {
            path: 'annonceurs',
            title: 'Annonceurs',
            loadComponent: () =>
              import('./campaigns/advertiser-list-page').then((m) => m.AdvertiserListPage),
          },
          {
            path: 'emplacements',
            title: 'Emplacements publicitaires',
            loadComponent: () => import('./campaigns/placement-page').then((m) => m.PlacementPage),
          },
          {
            path: 'nouvelle',
            title: 'Nouvelle campagne',
            canDeactivate: [confirmUnsavedChanges],
            loadComponent: () =>
              import('./campaigns/campaign-form-page').then((m) => m.CampaignFormPage),
          },
          {
            path: ':id',
            title: 'Campagne',
            loadComponent: () => import('./campaigns/campaign-page').then((m) => m.CampaignPage),
          },
          {
            path: ':id/modifier',
            title: 'Modifier la campagne',
            canDeactivate: [confirmUnsavedChanges],
            loadComponent: () =>
              import('./campaigns/campaign-form-page').then((m) => m.CampaignFormPage),
          },
        ],
      },
      {
        path: 'commercial',
        title: 'Tableau de bord commercial',
        canActivate: [canManagePremium],
        loadComponent: () => import('./commercial/commercial-page').then((m) => m.CommercialPage),
      },
      {
        path: 'abonnements',
        title: 'Abonnements Premium',
        canActivate: [canManagePremium],
        loadComponent: () =>
          import('./commercial/subscription-list-page').then((m) => m.SubscriptionListPage),
      },
      {
        path: 'paiements',
        title: 'Paiements Mobile Money',
        canActivate: [canManagePremium],
        loadComponent: () =>
          import('./commercial/payment-list-page').then((m) => m.PaymentListPage),
      },
      {
        path: 'depots',
        title: 'Dépôts à vérifier',
        canActivate: [canManagePremium],
        loadComponent: () => import('./deposits/deposit-list-page').then((m) => m.DepositListPage),
      },
      {
        path: 'depots/numeros',
        title: 'Numéros de dépôt',
        canActivate: [canManagePremium],
        loadComponent: () =>
          import('./deposits/deposit-account-page').then((m) => m.DepositAccountPage),
      },
      {
        path: 'statistiques',
        title: 'Statistiques et rapports',
        canActivate: [canManagePremium],
        loadComponent: () => import('./commercial/statistics-page').then((m) => m.StatisticsPage),
      },
      {
        path: 'formules',
        title: 'Formules Premium',
        canActivate: [canManagePremium],
        loadComponent: () => import('./premium/plan-list-page').then((m) => m.PlanListPage),
      },
      {
        path: 'comptes',
        canActivate: [canManageAccounts],
        children: [
          {
            path: '',
            title: 'Administrateurs',
            loadComponent: () =>
              import('./accounts/account-list-page').then((m) => m.AccountListPage),
          },
          {
            path: ':id',
            title: 'Compte',
            loadComponent: () => import('./accounts/account-page').then((m) => m.AccountPage),
          },
        ],
      },
      {
        path: 'candidats',
        title: 'Candidats (Utilisateurs)',
        canActivate: [canManageAccounts],
        loadComponent: () =>
          import('./candidates/candidate-list-page').then((m) => m.CandidateListPage),
      },
      {
        path: 'roles',
        title: 'Rôles & Permissions',
        canActivate: [canManageAccounts],
        loadComponent: () => import('./accounts/role-list-page').then((m) => m.RoleListPage),
      },
      {
        path: 'parametres',
        title: 'Paramètres généraux',
        canActivate: [canManageAccounts],
        loadComponent: () => import('./settings/settings-page').then((m) => m.SettingsPage),
      },
      {
        path: 'journal',
        title: 'Journal d’audit',
        canActivate: [canManageAccounts],
        loadComponent: () => import('./audit/audit-log-page').then((m) => m.AuditLogPage),
      },
      {
        path: 'mon-compte',
        title: 'Mon compte',
        loadComponent: () => import('./auth/my-account-page').then((m) => m.MyAccountPage),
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
