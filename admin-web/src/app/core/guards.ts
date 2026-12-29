import { inject } from '@angular/core';
import { CanActivateChildFn, CanActivateFn, CanDeactivateFn, Router } from '@angular/router';
import { Session } from './session';

// Ces gardes guident la navigation. Les droits réels sont contrôlés par le backend.

export const isSignedIn: CanActivateFn = (_route, state) =>
  inject(Session).user()
    ? true
    : inject(Router).createUrlTree(['/connexion'], { queryParams: { retour: state.url } });

export const canManageNotices: CanActivateFn = () =>
  inject(Session).canManageNotices() ? true : inject(Router).createUrlTree(['/acces-refuse']);

export const canManagePremium: CanActivateFn = () =>
  inject(Session).canManagePremium() ? true : inject(Router).createUrlTree(['/acces-refuse']);

export const canManageAdvertising: CanActivateFn = () =>
  inject(Session).canManageAdvertising() ? true : inject(Router).createUrlTree(['/acces-refuse']);

export const canManageAccounts: CanActivateFn = () =>
  inject(Session).canManageAccounts() ? true : inject(Router).createUrlTree(['/acces-refuse']);

/** Première page utile au rôle de la personne. */
export const homePage = () =>
  !inject(Session).canManageNotices() && inject(Session).canManageAdvertising()
    ? '/campagnes'
    : '/avis';

/** Un mot de passe provisoire se remplace avant toute autre chose. */
export const hasOwnPassword: CanActivateChildFn = (_route, state) =>
  !inject(Session).mustChangePassword() || state.url.split('?')[0] === '/mon-compte'
    ? true
    : inject(Router).createUrlTree(['/mon-compte']);

export interface HasUnsavedChanges {
  hasUnsavedChanges(): boolean;
}

export const confirmUnsavedChanges: CanDeactivateFn<HasUnsavedChanges> = (page) =>
  !page.hasUnsavedChanges() ||
  window.confirm('Vos modifications ne sont pas enregistrées. Quitter cette page ?');
