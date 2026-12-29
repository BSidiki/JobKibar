import { eventLabel as accountEventLabel } from '../accounts/labels';
import { AuditEntry, AuditSubject } from '../core/models';
import { eventLabel as noticeEventLabel } from '../notices/labels';

export const SUBJECT_LABELS: Record<AuditSubject, string> = {
  NOTICE: 'Avis',
  REPORT: 'Signalement',
  ORGANIZATION: 'Organisme',
  SOURCE: 'Source',
  CATEGORY: 'Catégorie',
  COUNTRY: 'Pays',
  ACCOUNT: 'Compte',
  PLAN: 'Formule Premium',
  ADVERTISER: 'Annonceur',
  CAMPAIGN: 'Campagne',
};

const OTHER_LABELS: Record<string, string> = {
  LOGIN: 'Connexion',
  CORRIGE: 'Signalement marqué corrigé',
  SANS_SUITE: 'Signalement classé sans suite',
  START_CAMPAIGN: 'Mise en diffusion',
  STOP_CAMPAIGN: 'Suspension de la diffusion',
  SET_IMAGE: "Ajout ou remplacement de l'image",
  REMOVE_IMAGE: "Retrait de l'image",
};

export function auditLabel({ subjectType, action }: AuditEntry): string {
  return (
    OTHER_LABELS[action] ??
    (subjectType === 'NOTICE' ? noticeEventLabel(action) : accountEventLabel(action))
  );
}

/** Page de l'élément concerné, si elle existe. */
export function auditLink({ subjectType, subjectId }: AuditEntry): string[] | null {
  switch (subjectType) {
    case 'NOTICE':
    case 'REPORT':
      return ['/avis', subjectId];
    case 'ACCOUNT':
      return ['/comptes', subjectId];
    case 'CAMPAIGN':
      return ['/campagnes', subjectId];
    default:
      return null;
  }
}
