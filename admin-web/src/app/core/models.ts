/** Contrats de l'API, décrits dans docs/development/API.md. Les dates sans heure sont au format AAAA-MM-JJ. */

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export const ROLES = ['SUPER_ADMIN', 'ADMIN_RECRUITMENT', 'ADMIN_COMMERCIAL'] as const;
export type Role = (typeof ROLES)[number];

/** Personne connectée. */
export interface User {
  id: string;
  email: string;
  fullName: string;
  roles: string[];
  /** Mot de passe provisoire : l'API n'accepte que son remplacement. */
  mustChangePassword: boolean;
}

/** Compte administrateur, vu par un super administrateur. */
export interface Account {
  id: string;
  email: string;
  fullName: string;
  roles: Role[];
  active: boolean;
  /** Absent dès que la personne a choisi son propre mot de passe. */
  temporaryPasswordExpiresAt: string | null;
  lastLoginAt: string | null;
  createdAt: string;
}

export const CANDIDATE_STATES = ['ACTIF', 'NON_VERIFIE', 'SUSPENDU'] as const;
export type CandidateState = (typeof CANDIDATE_STATES)[number];

/** Compte candidat, vu par un super administrateur. */
export interface Candidate {
  id: string;
  email: string;
  fullName: string | null;
  phone: string | null;
  /** D'après l'indicatif du téléphone. */
  country: string | null;
  state: CandidateState;
  emailVerified: boolean;
  createdAt: string;
  lastLoginAt: string | null;
}

export interface CandidateCounts {
  total: number;
  active: number;
  unverified: number;
  suspended: number;
}

export interface PlatformSettings {
  version: number;
  advertisingEnabled: boolean;
  alertEmailsEnabled: boolean;
  orangeMoneyEnabled: boolean;
  moovMoneyEnabled: boolean;
  corisMoneyEnabled: boolean;
  waveEnabled: boolean;
  /** Dépendent du serveur, pas de cette page. */
  mailConfigured: boolean;
  paymentProvider: string | null;
}

export interface AccountRequest {
  email: string;
  fullName: string;
  roles: Role[];
}

/** Le mot de passe n'est communiqué que dans cette réponse. */
export interface TemporaryPassword {
  user: Account;
  temporaryPassword: string;
}

export interface AccountEvent {
  action: string;
  detail: string | null;
  actorName: string | null;
  createdAt: string;
}

export interface TokenResponse {
  accessToken: string;
  refreshToken: string;
  user: User;
}

export const NOTICE_STATUSES = [
  'BROUILLON',
  'A_VERIFIER',
  'VALIDE',
  'PUBLIE',
  'SUSPENDU',
  'EXPIRE',
  'REJETE',
  'ARCHIVE',
] as const;
export type NoticeStatus = (typeof NOTICE_STATUSES)[number];

export const NOTICE_TYPES = [
  'CDI',
  'CDD',
  'STAGE',
  'CONCOURS',
  'CONSULTANCE',
  'BOURSE',
  'FORMATION',
] as const;
export type NoticeType = (typeof NOTICE_TYPES)[number];

export type NoticeLanguage = 'FR' | 'EN';

export type NoticeAction =
  | 'SUBMIT'
  | 'VALIDATE'
  | 'REJECT'
  | 'PUBLISH'
  | 'SUSPEND'
  | 'RESUME'
  | 'RETURN_TO_DRAFT'
  | 'ARCHIVE';

export interface NoticeRequest {
  title: string;
  description: string | null;
  language: NoticeLanguage | null;
  organizationId: string | null;
  countryId: string | null;
  categoryId: string | null;
  sourceId: string | null;
  sourceUrl: string | null;
  publicationDate: string | null;
  type: NoticeType | null;
  deadline: string | null;
  positionCount: number | null;
  educationLevel: string | null;
  locality: string | null;
  applicationUrl: string | null;
}

export interface Notice extends NoticeRequest {
  id: string;
  version: number;
  status: NoticeStatus;
  organizationName: string | null;
  countryCode: string | null;
  categoryCode: string | null;
  sourceName: string | null;
  validatedByName: string | null;
  validatedAt: string | null;
  publishedAt: string | null;
  /** Dépôt par la collecte assistée ; absent pour un avis saisi à la main. */
  collectedAt: string | null;
  /** Nom de l'organisme tel qu'écrit par la source collectée. */
  collectedOrganization: string | null;
  missingFields: string[];
  allowedActions: NoticeAction[];
  createdAt: string;
  updatedAt: string;
}

/** Avis qui décrit peut-être la même offre. */
export interface NoticeDuplicate {
  id: string;
  title: string;
  status: NoticeStatus;
  organizationName: string | null;
  sourceName: string | null;
  deadline: string | null;
}

export interface NoticeEvent {
  action: string;
  fromStatus: NoticeStatus | null;
  toStatus: NoticeStatus;
  comment: string | null;
  /** Absent pour une action automatique. */
  actorName: string | null;
  createdAt: string;
}

export const DOCUMENT_KINDS = ['AVIS_ORIGINAL', 'PIECE_JOINTE'] as const;
export type DocumentKind = (typeof DOCUMENT_KINDS)[number];

/** PDF joint à un avis. */
export interface NoticeDocument {
  id: string;
  kind: DocumentKind;
  fileName: string;
  /** En octets. */
  size: number;
  addedAt: string;
}

export type TranslationState = 'ABSENTE' | 'A_VERIFIER' | 'VERIFIEE' | 'PERIMEE';

/** Traduction d'un avis, existante ou à faire. */
export interface Translation {
  state: TranslationState;
  /** Faux si l'avis est archivé, ou si son texte ou sa langue manque. */
  editable: boolean;
  /** Langue de la traduction ; absente tant que celle de l'original manque. */
  language: NoticeLanguage | null;
  title: string | null;
  description: string | null;
  /** Identifie le texte original relu : l'API refuse la traduction s'il a changé depuis. */
  originalFingerprint: string | null;
  version: number | null;
  verifiedByName: string | null;
  verifiedAt: string | null;
  updatedAt: string | null;
}

export interface TranslationRequest {
  title: string;
  description: string;
  /** Vrai si la traduction a été comparée avec l'original ; faux la masque au public. */
  verified: boolean;
  originalFingerprint: string;
  version: number | null;
}

/** Deux avis qui décrivent peut-être la même offre. */
export interface DuplicatePair {
  samePage: boolean;
  /** Ressemblance des titres, en pourcentage. */
  likeness: number;
  first: Notice;
  second: Notice;
}

/** Pays ou catégorie. */
export interface Reference {
  id: string;
  code: string;
  nameFr: string;
  nameEn: string;
  active: boolean;
}

export interface CategoryRequest {
  /** Fixé à la création. */
  code: string;
  nameFr: string;
  nameEn: string;
  active: boolean;
}

export const ORGANIZATION_SECTORS = [
  'ADMINISTRATION',
  'ENTREPRISE_PUBLIQUE',
  'ENTREPRISE_PRIVEE',
  'ONG',
  'ORGANISATION_INTERNATIONALE',
] as const;
export type OrganizationSector = (typeof ORGANIZATION_SECTORS)[number];

export interface Organization {
  id: string;
  name: string;
  acronym: string | null;
  countryId: string | null;
  countryCode: string | null;
  websiteUrl: string | null;
  sector: OrganizationSector | null;
  active: boolean;
}

export interface OrganizationRequest {
  name: string;
  acronym: string | null;
  countryId: string | null;
  websiteUrl: string | null;
  sector: OrganizationSector | null;
  active: boolean;
}

export interface Source {
  id: string;
  name: string;
  url: string;
  countryId: string | null;
  countryCode: string | null;
  organizationId: string | null;
  organizationName: string | null;
  collectionAuthorized: boolean;
  active: boolean;
}

export interface SourceRequest {
  name: string;
  url: string;
  countryId: string | null;
  organizationId: string | null;
  collectionAuthorized: boolean;
  active: boolean;
}

export const REPORT_STATUSES = ['A_TRAITER', 'CORRIGE', 'SANS_SUITE'] as const;
export type ReportStatus = (typeof REPORT_STATUSES)[number];

export const REPORT_REASONS = [
  'DATE_LIMITE',
  'LIEN',
  'CONTENU',
  'OFFRE_CLOSE',
  'FRAUDE',
  'AUTRE',
] as const;
export type ReportReason = (typeof REPORT_REASONS)[number];

/** Signalement anonyme d'un visiteur. */
export interface Report {
  id: string;
  noticeId: string;
  noticeTitle: string;
  noticeStatus: NoticeStatus;
  reason: ReportReason;
  message: string | null;
  status: ReportStatus;
  /** Note de l'administrateur. */
  comment: string | null;
  handledByName: string | null;
  handledAt: string | null;
  createdAt: string;
}

export interface ReportHandling {
  ids: string[];
  outcome: Exclude<ReportStatus, 'A_TRAITER'>;
  comment: string | null;
}

export interface PremiumPlanRequest {
  nameFr: string;
  nameEn: string;
  durationDays: number;
  /** Francs CFA, sans centimes. */
  price: number;
  active: boolean;
}

export interface PremiumPlan extends PremiumPlanRequest {
  id: string;
  currency: string;
}

export const AUDIT_SUBJECTS = [
  'NOTICE',
  'REPORT',
  'ORGANIZATION',
  'SOURCE',
  'CATEGORY',
  'COUNTRY',
  'ACCOUNT',
  'PLAN',
  'ADVERTISER',
  'CAMPAIGN',
  'CANDIDATE',
  'SETTINGS',
  'PAYMENT',
  'DEPOSIT_ACCOUNT',
] as const;
export type AuditSubject = (typeof AUDIT_SUBJECTS)[number];

/** Ligne du journal des actions, lue par un super administrateur. */
export interface AuditEntry {
  id: string;
  subjectType: AuditSubject;
  /** Pour un signalement, l'avis signalé. */
  subjectId: string;
  subjectLabel: string;
  action: string;
  /** Avis seulement. */
  fromStatus: NoticeStatus | null;
  toStatus: NoticeStatus | null;
  detail: string | null;
  /** Absents pour une action automatique. */
  actorId: string | null;
  actorName: string | null;
  createdAt: string;
}

/** Annonceur. Seul son nom est montré au public. */
export const ADVERTISER_KINDS = [
  'ENTREPRISE',
  'BANQUE',
  'INSTITUTION',
  'MINISTERE',
  'ONG',
] as const;
export type AdvertiserKind = (typeof ADVERTISER_KINDS)[number];

export interface AdvertiserRequest {
  name: string;
  contactName: string | null;
  contactPhone: string | null;
  contactEmail: string | null;
  kind: AdvertiserKind | null;
  countryCode: string | null;
}

export interface Advertiser extends AdvertiserRequest {
  id: string;
  /** Brouillons compris. */
  campaigns: number;
  /** Campagnes affichées aujourd'hui. */
  running: number;
  createdAt: string;
}

export const CAMPAIGN_STATES = [
  'EN_COURS',
  'PROGRAMMEE',
  'BROUILLON',
  'SUSPENDUE',
  'TERMINEE',
] as const;
export type CampaignState = (typeof CAMPAIGN_STATES)[number];

/** Liste d'accueil ou fiche d'un avis. */
export const PLACEMENTS = ['LISTE', 'FICHE'] as const;
export type Placement = (typeof PLACEMENTS)[number];

export interface CampaignRequest {
  advertiserId: string;
  /** Nom interne. */
  name: string;
  placement: Placement;
  /** Codes des pays. */
  countries: string[];
  /** Jours inclus, en UTC. */
  startDate: string;
  endDate: string;
  titleFr: string;
  textFr: string;
  titleEn: string | null;
  textEn: string | null;
  targetUrl: string | null;
  /** Francs CFA, sans centimes. */
  price: number | null;
}

export interface Campaign extends CampaignRequest {
  id: string;
  version: number;
  state: CampaignState;
  advertiserName: string;
  image: { id: string; size: number; width: number; height: number } | null;
  views: number;
  clicks: number;
}

export interface CampaignDay {
  day: string;
  views: number;
  clicks: number;
}

/** Valeur actuelle, et valeur trente jours plus tôt. */
export interface Indicator {
  total: number;
  thirtyDaysAgo: number;
}

export interface Dashboard {
  publishedNotices: Indicator;
  candidates: Indicator;
  organizations: Indicator;
  premiumSubscribers: Indicator;
  /** Avis en ligne à la fin de chaque mois (AAAA-MM), ou maintenant pour le dernier. */
  publishedByMonth: { month: string; count: number }[];
  publishedByCountry: { countryCode: string; countryName: string; count: number }[];
}

/** Collecte assistée et référentiels, en totaux. */
/** Offre d'une liste importée. Les pays et catégories sont désignés par leur code. */
export interface OfferImport {
  sourceUrl: string;
  title: string;
  description: string | null;
  language: NoticeLanguage | null;
  organizationName: string | null;
  countryCode: string | null;
  categoryCode: string | null;
  publicationDate: string | null;
  type: NoticeType | null;
  deadline: string | null;
  positionCount: number | null;
  educationLevel: string | null;
  locality: string | null;
  applicationUrl: string | null;
  /** Informations sans champ correspondant, gardées dans l'historique de l'avis. */
  comment: string | null;
}

/** Ce que l'administrateur a décidé pour l'organisme et la source d'une offre importée. */
export interface OfferReferenceChoice {
  organizationId: string | null;
  createOrganization: boolean;
  createSource: boolean;
}

export interface ReferenceMatch {
  id: string;
  name: string;
  detail: string | null;
}

/** Rapprochement de l'organisme et du site d'une offre avec les fiches existantes. */
export interface OfferReferences {
  organization: ReferenceMatch | null;
  similarOrganizations: ReferenceMatch[];
  /** Fiche à créer si aucune ne convient. */
  newOrganization: { name: string; acronym: string | null } | null;
  source: ReferenceMatch | null;
  /** Absente si le site a déjà une ou plusieurs sources. */
  newSource: { name: string; url: string } | null;
}

export interface OfferImportResult {
  /** COMPLETED : brouillon déjà connu, dont l'organisme ou la source manquait. */
  outcome: 'CREATED' | 'COMPLETED' | 'ALREADY_KNOWN';
  noticeId: string;
  title: string;
}

export interface CollectionOverview {
  sources: Indicator;
  organizations: Indicator;
  categories: Indicator;
  sectors: number;
  /** Paires d'avis à comparer. */
  duplicates: number;
  collected: {
    detected: number;
    today: number;
    /** Brouillons auxquels il manque une information obligatoire. */
    toComplete: number;
    /** Brouillons complets, pas encore relus. */
    toReview: number;
    inReview: number;
    ready: number;
    /** Rejetés ou archivés. */
    setAside: number;
  };
  sourceStates: { authorized: number; unauthorized: number; inactive: number };
  /** Dépôts de chaque mois (AAAA-MM). */
  collectedByMonth: { month: string; count: number }[];
  lastCollectedAt: string | null;
}

export interface ReferenceUsage {
  sources: {
    sourceId: string;
    notices: number;
    collected: number;
    lastCollectedAt: string | null;
  }[];
  categories: { categoryId: string; notices: number; published: number }[];
  sectors: { sector: OrganizationSector; organizations: number; published: number }[];
}

export const PAYMENT_METHODS = ['ORANGE_MONEY', 'MOOV_MONEY', 'CORIS_MONEY', 'WAVE'] as const;
export type PaymentMethod = (typeof PAYMENT_METHODS)[number];
export const PAYMENT_STATUSES = ['CONFIRME', 'EN_ATTENTE', 'ECHOUE', 'EXPIRE'] as const;
export type PaymentStatus = (typeof PAYMENT_STATUSES)[number];
export const SUBSCRIPTION_STATES = [
  'ACTIF',
  'A_VENIR',
  'EN_ATTENTE',
  'EXPIRE',
  'NON_PAYE',
] as const;
export type SubscriptionState = (typeof SUBSCRIPTION_STATES)[number];

/** Paiement d'un candidat. Le nom et l'adresse manquent si le compte a été supprimé. */
export interface Payment {
  reference: string;
  status: PaymentStatus;
  method: PaymentMethod | null;
  amount: number;
  currency: string;
  /** Fait avec le faux prestataire de développement. */
  simulated: boolean;
  plan: string | null;
  buyerName: string | null;
  buyerEmail: string | null;
  createdAt: string;
  confirmedAt: string | null;
}

export const DEPOSIT_STATUSES = ['A_VERIFIER', 'VALIDE', 'REFUSE'] as const;
export type DepositStatus = (typeof DEPOSIT_STATUSES)[number];

/** Dépôt direct déclaré par un candidat. Nom, adresse et téléphone manquent si le compte a été supprimé. */
export interface Deposit {
  id: string;
  reference: string;
  status: DepositStatus;
  method: PaymentMethod;
  amount: number;
  plan: string | null;
  /** Numéro de JobKibar montré à la personne. */
  accountNumber: string;
  transactionId: string;
  declarations: number;
  declaredAt: string;
  senderPhone: string | null;
  hasProof: boolean;
  buyerName: string | null;
  buyerEmail: string | null;
  decidedBy: string | null;
  decidedAt: string | null;
  refusalReason: string | null;
}

export interface DepositAccountRequest {
  countryCode: string;
  method: PaymentMethod;
  number: string;
  holderName: string;
  /** Code à composer, `{montant}` à la place du prix ; `null` pour un opérateur sans code, comme Wave. */
  ussdCode: string | null;
  active: boolean;
}

/** Numéro où les candidats déposent leur paiement. */
export interface DepositAccount extends DepositAccountRequest {
  id: string;
  countryName: string;
  /** Faux aussi si le pays n'est plus couvert ou l'opérateur désactivé. */
  open: boolean;
  updatedAt: string;
}

export interface Subscription {
  id: string;
  state: SubscriptionState;
  plan: string;
  subscriberName: string | null;
  subscriberEmail: string;
  subscriberPhone: string | null;
  paymentReference: string;
  createdAt: string;
  startsAt: string | null;
  endsAt: string | null;
}

/** Valeur de la période, et de celle de même durée qui la précède. */
export interface Change {
  total: number;
  previous: number;
}

/** Montants en francs CFA. */
export interface Revenue {
  premium: number;
  /** Montants convenus avec les annonceurs : rien n'est encaissé dans JobKibar. */
  campaigns: number;
}

export interface CommercialReport {
  from: string;
  to: string;
  subscribers: Change;
  payments: Change;
  candidates: Change;
  advertisers: Change;
  runningCampaigns: Change;
  revenue: Revenue;
  previousRevenue: Revenue;
  /** Par jour jusqu'à 31 jours, par mois au-delà. */
  revenueSeries: ({ start: string } & Revenue)[];
  subscribersByPlan: { plan: string; count: number }[];
  salesByPlan: { plan: string; count: number; amount: number }[];
  paymentsByMethod: { method: PaymentMethod | null; count: number; amount: number }[];
  paymentsByStatus: { status: PaymentStatus; count: number }[];
  campaignsByState: { state: CampaignState; count: number }[];
  audience: { views: number; clicks: number };
  previousAudience: { views: number; clicks: number };
  placements: { placement: Placement; running: number; views: number; clicks: number }[];
  candidatesByMonth: { month: string; count: number }[];
}
