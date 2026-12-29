import { CampaignState, Placement } from '../core/models';

export const STATE_LABELS: Record<CampaignState, string> = {
  BROUILLON: 'Brouillon',
  PROGRAMMEE: 'Programmée',
  EN_COURS: 'En cours',
  SUSPENDUE: 'Suspendue',
  TERMINEE: 'Terminée',
};

export const PLACEMENT_LABELS: Record<Placement, string> = {
  LISTE: 'Liste des avis',
  FICHE: "Fiche d'un avis",
};

/** Part des affichages suivis d'un clic, par exemple « 2,5 % ». */
export function clickRate(views: number, clicks: number): string {
  return views
    ? `${((100 * clicks) / views).toLocaleString('fr-FR', { maximumFractionDigits: 1 })} %`
    : '–';
}
