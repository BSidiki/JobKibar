import { CollectionOverview, Notice, NoticeStatus } from '../core/models';
import { STATUS_LABELS } from '../notices/labels';

type Collected = CollectionOverview['collected'];

export interface Stage {
  /** Valeur dans l'adresse. */
  value: string;
  label: string;
  status: NoticeStatus;
  complete?: boolean;
  count: (collected: Collected) => number;
}

/** Étapes de la revue d'un avis collecté, dans l'ordre. */
export const STAGES: Stage[] = [
  {
    value: 'nouveaux',
    label: 'Nouveaux',
    status: 'BROUILLON',
    complete: true,
    count: ({ toReview }) => toReview,
  },
  {
    value: 'a-completer',
    label: 'À compléter',
    status: 'BROUILLON',
    complete: false,
    count: ({ toComplete }) => toComplete,
  },
  {
    value: 'a-revoir',
    label: 'À revoir',
    status: 'A_VERIFIER',
    count: ({ inReview }) => inReview,
  },
  { value: 'prets', label: 'Prêts à publier', status: 'VALIDE', count: ({ ready }) => ready },
];

/** Pastille d'un avis collecté : l'étape de la revue, puis le statut ordinaire une fois la revue finie. */
export function stageBadge({ status, missingFields }: Notice): { label: string; tone: string } {
  switch (status) {
    case 'BROUILLON':
      return missingFields.length
        ? { label: 'À compléter', tone: 'gold' }
        : { label: 'Nouveau', tone: 'green' };
    case 'A_VERIFIER':
      return { label: 'À revoir', tone: 'blue' };
    case 'VALIDE':
      return { label: 'Prêt à publier', tone: 'violet' };
    default:
      return {
        label: STATUS_LABELS[status],
        tone: status === 'PUBLIE' ? 'green' : status === 'ARCHIVE' ? 'grey' : 'red',
      };
  }
}
