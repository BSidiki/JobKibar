import {
  AdvertiserKind,
  CampaignState,
  PaymentMethod,
  PaymentStatus,
  SubscriptionState,
} from '../core/models';
import { SectionTab } from '../shared/section-tabs';

export const COMMERCIAL_TABS: SectionTab[] = [
  { path: '/commercial', icon: 'layout-grid', label: 'Vue d’ensemble' },
  { path: '/abonnements', icon: 'crown', label: 'Abonnements Premium' },
  { path: '/paiements', icon: 'device-mobile', label: 'Paiements Mobile Money' },
  { path: '/campagnes/annonceurs', icon: 'users', label: 'Annonceurs' },
  { path: '/campagnes', icon: 'speakerphone', label: 'Campagnes publicitaires' },
  { path: '/statistiques', icon: 'chart-bar', label: 'Statistiques & Revenus' },
];

interface View {
  label: string;
  tone: string;
}

export const METHOD_LABELS: Record<PaymentMethod, string> = {
  ORANGE_MONEY: 'Orange Money',
  MOOV_MONEY: 'Moov Money',
  CORIS_MONEY: 'Coris Money',
};

export const PAYMENT_VIEWS: Record<PaymentStatus, View> = {
  CONFIRME: { label: 'Réussi', tone: 'green' },
  EN_ATTENTE: { label: 'En attente', tone: 'gold' },
  ECHOUE: { label: 'Échoué', tone: 'red' },
  EXPIRE: { label: 'Abandonné', tone: 'grey' },
};

export const SUBSCRIPTION_VIEWS: Record<SubscriptionState, View & { tab: string }> = {
  ACTIF: { label: 'Actif', tab: 'Abonnés', tone: 'green' },
  A_VENIR: { label: 'À venir', tab: 'À venir', tone: 'blue' },
  EN_ATTENTE: { label: 'En attente', tab: 'En attente', tone: 'gold' },
  EXPIRE: { label: 'Expiré', tab: 'Expirés', tone: 'red' },
  NON_PAYE: { label: 'Non payé', tab: 'Non payés', tone: 'grey' },
};

export const KIND_LABELS: Record<AdvertiserKind, string> = {
  ENTREPRISE: 'Entreprise',
  BANQUE: 'Banque',
  INSTITUTION: 'Institution',
  MINISTERE: 'Ministère',
  ONG: 'ONG',
};

/** Une couleur par rang, dans l'ordre des formules. */
export const PLAN_COLORS = ['#0a7a33', '#fcc104', '#c50011', '#0b57c2', '#6a1fc9', '#6b7480'];

export const CAMPAIGN_STATE_COLORS: Record<CampaignState, string> = {
  EN_COURS: '#0a7a33',
  PROGRAMMEE: '#fcc104',
  TERMINEE: '#c50011',
  SUSPENDUE: '#9aa3ad',
  BROUILLON: '#0b57c2',
};

export const PREMIUM_COLOR = '#0a7a33';
export const CAMPAIGN_COLOR = '#fcc104';
