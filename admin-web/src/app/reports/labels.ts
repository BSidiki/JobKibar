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
  A_TRAITER: 'À traiter',
  CORRIGE: 'Corrigé',
  SANS_SUITE: 'Sans suite',
};
