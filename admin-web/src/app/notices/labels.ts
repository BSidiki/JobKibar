import {
  NoticeAction,
  NoticeLanguage,
  NoticeStatus,
  NoticeType,
  TranslationState,
} from '../core/models';
import { IconName } from '../shared/icon-paths';

export const STATUS_LABELS: Record<NoticeStatus, string> = {
  BROUILLON: 'Brouillon',
  A_VERIFIER: 'En validation',
  VALIDE: 'Validé',
  PUBLIE: 'Publié',
  SUSPENDU: 'Suspendu',
  EXPIRE: 'Expiré',
  REJETE: 'Rejeté',
  ARCHIVE: 'Archivé',
};

export const TYPE_LABELS: Record<NoticeType, string> = {
  CDI: 'CDI',
  CDD: 'CDD',
  STAGE: 'Stage',
  CONCOURS: 'Concours',
  CONSULTANCE: 'Consultance',
  BOURSE: 'Bourse',
  FORMATION: 'Formation',
};

export const LANGUAGE_LABELS: Record<NoticeLanguage, string> = { FR: 'Français', EN: 'Anglais' };

export const TRANSLATION_STATE_LABELS: Record<TranslationState, string> = {
  ABSENTE: 'Pas encore traduit : le public voit seulement le texte original.',
  A_VERIFIER: 'Traduction enregistrée, à relire. Le public ne la voit pas.',
  VERIFIEE: 'Traduction validée. Elle accompagne le texte original quand l’avis est publié.',
  PERIMEE:
    'Le texte original a changé depuis cette traduction. Le public ne la voit plus : reprenez-la.',
};

export const FIELD_LABELS: Record<string, string> = {
  title: 'Titre',
  description: 'Texte de l’avis',
  language: 'Langue du texte',
  organizationId: 'Organisme',
  countryId: 'Pays',
  categoryId: 'Catégorie',
  sourceId: 'Source',
  sourceUrl: 'Lien vers l’avis d’origine',
  publicationDate: 'Date de publication',
};

const EVENT_LABELS: Record<string, string> = {
  CREATE: 'Création',
  UPDATE: 'Modification',
  SUBMIT: 'Envoi en validation',
  VALIDATE: 'Validation',
  REJECT: 'Rejet',
  PUBLISH: 'Publication',
  SUSPEND: 'Suspension',
  RESUME: 'Remise en ligne',
  RETURN_TO_DRAFT: 'Retour en brouillon',
  ARCHIVE: 'Archivage',
  EXPIRE: 'Expiration automatique',
  COLLECT: 'Dépôt par la collecte',
  IMPORT: 'Import d’une liste d’offres',
  ADD_DOCUMENT: 'Ajout d’un PDF',
  REMOVE_DOCUMENT: 'Retrait d’un PDF',
  TRANSLATE: 'Traduction enregistrée, à relire',
  VERIFY_TRANSLATION: 'Traduction validée',
};

export function eventLabel(action: string): string {
  return EVENT_LABELS[action] ?? action;
}

export interface ActionView {
  /** Libellé du bouton. */
  label: string;
  /** Message affiché une fois l'action faite. */
  done: string;
  style: 'primary' | 'secondary' | 'danger';
  icon: IconName;
  /** Demande de confirmation ; sans elle, l'action part au premier clic. */
  confirm?: { text: string; comment?: 'required' | 'optional' };
}

export const ACTIONS: Record<NoticeAction, ActionView> = {
  SUBMIT: {
    label: 'Mettre en validation',
    done: 'Avis mis en validation.',
    icon: 'send',
    style: 'primary',
  },
  VALIDATE: {
    label: 'Valider',
    done: 'Avis validé. Il reste à le publier.',
    icon: 'check',
    style: 'primary',
    confirm: {
      text: 'Confirmez que vous avez comparé cet avis avec l’avis d’origine. Votre nom sera enregistré comme validateur.',
    },
  },
  PUBLISH: {
    label: 'Publier',
    done: 'Avis publié : il est maintenant visible du public.',
    icon: 'world',
    style: 'primary',
    confirm: { text: 'L’avis sera immédiatement visible du public.' },
  },
  RESUME: {
    label: 'Remettre en ligne',
    done: 'Avis remis en ligne.',
    icon: 'world',
    style: 'primary',
    confirm: { text: 'L’avis sera de nouveau visible du public.' },
  },
  RETURN_TO_DRAFT: {
    label: 'Repasser en brouillon',
    done: 'Avis repassé en brouillon.',
    icon: 'arrow-left',
    style: 'secondary',
    confirm: {
      text: 'L’avis redevient modifiable, mais devra être vérifié et validé de nouveau avant publication.',
      comment: 'optional',
    },
  },
  REJECT: {
    label: 'Rejeter',
    done: 'Avis rejeté.',
    icon: 'x',
    style: 'danger',
    confirm: { text: 'L’avis ne sera pas publié.', comment: 'required' },
  },
  SUSPEND: {
    label: 'Suspendre',
    done: 'Avis suspendu : il n’est plus visible du public.',
    icon: 'alert-triangle',
    style: 'danger',
    confirm: { text: 'L’avis ne sera plus visible du public.', comment: 'required' },
  },
  ARCHIVE: {
    label: 'Archiver',
    done: 'Avis archivé.',
    icon: 'archive',
    style: 'danger',
    confirm: {
      text: 'L’archivage est définitif : l’avis ne pourra plus être modifié ni republié.',
      comment: 'optional',
    },
  },
};
