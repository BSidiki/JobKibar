import { CandidateState } from '../core/models';

export const CANDIDATE_VIEWS: Record<CandidateState, { label: string; tone: string }> = {
  ACTIF: { label: 'Actif', tone: 'green' },
  NON_VERIFIE: { label: 'E-mail à vérifier', tone: 'gold' },
  SUSPENDU: { label: 'Suspendu', tone: 'red' },
};
