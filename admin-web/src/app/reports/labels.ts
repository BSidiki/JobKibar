import { ReportReason, ReportStatus } from '../core/models';

export const REASON_LABELS: Record<ReportReason, string> = {
  DATE_LIMITE: 'Date limite incorrecte',
  LIEN: 'Lien qui ne fonctionne pas',
  CONTENU: 'Autre information incorrecte',
  OFFRE_CLOSE: 'Offre close ou retirée',
  FRAUDE: 'Offre suspecte',
  AUTRE: 'Autre problème',
};

export const REPORT_STATUS_LABELS: Record<ReportStatus, string> = {
  A_TRAITER: 'En attente',
  CORRIGE: 'Traité',
  SANS_SUITE: 'Rejeté',
};

export const REPORT_TONES: Record<ReportStatus, string> = {
  A_TRAITER: 'gold',
  CORRIGE: 'green',
  SANS_SUITE: 'red',
};
