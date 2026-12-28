import { Account, Role } from '../core/models';

export const ROLE_LABELS: Record<Role, string> = {
  SUPER_ADMIN: 'Super administrateur',
  ADMIN_RECRUITMENT: 'Administrateur recrutement',
  ADMIN_COMMERCIAL: 'Administrateur commercial',
};

export const ROLE_HINTS: Record<Role, string> = {
  SUPER_ADMIN: 'Accès complet, y compris aux comptes.',
  ADMIN_RECRUITMENT: 'Saisie, vérification et publication des avis, organismes et sources.',
  ADMIN_COMMERCIAL: "Annonceurs et campagnes. Aucun écran n'existe encore pour ce rôle.",
};

const EVENT_LABELS: Record<string, string> = {
  CREATE: 'Création',
  UPDATE: 'Modification',
  DEACTIVATE: 'Désactivation',
  REACTIVATE: 'Réactivation',
  RESET_PASSWORD: 'Remise d’un mot de passe provisoire',
  CHANGE_PASSWORD: 'Changement de mot de passe',
};

export function roleNames(roles: string[]): string {
  return roles.map((role) => ROLE_LABELS[role as Role] ?? role).join(', ');
}

export function eventLabel(action: string): string {
  return EVENT_LABELS[action] ?? action;
}

export function temporaryPasswordExpired({ temporaryPasswordExpiresAt }: Account): boolean {
  return !!temporaryPasswordExpiresAt && Date.parse(temporaryPasswordExpiresAt) <= Date.now();
}
