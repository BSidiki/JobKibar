import { inject } from '@angular/core';
import { CanActivateFn, CanDeactivateFn, Router } from '@angular/router';
import { Session } from './session';

// Ces gardes guident la navigation. Les droits réels sont contrôlés par le backend.

export const isSignedIn: CanActivateFn = (_route, state) =>
  inject(Session).user()
    ? true
    : inject(Router).createUrlTree(['/connexion'], { queryParams: { retour: state.url } });

export const canManageNotices: CanActivateFn = () =>
  inject(Session).canManageNotices() ? true : inject(Router).createUrlTree(['/acces-refuse']);

export interface HasUnsavedChanges {
  hasUnsavedChanges(): boolean;
}

export const confirmUnsavedChanges: CanDeactivateFn<HasUnsavedChanges> = (page) =>
  !page.hasUnsavedChanges() ||
  window.confirm('Vos modifications ne sont pas enregistrées. Quitter cette page ?');
