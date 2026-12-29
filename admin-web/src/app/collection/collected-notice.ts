import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import {
  Component,
  ElementRef,
  computed,
  inject,
  input,
  linkedSignal,
  output,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';
import { toApiError } from '../core/api-error';
import {
  Notice,
  NoticeAction,
  NoticeDocument,
  NoticeDuplicate,
  NoticeEvent,
  Page,
  Source,
} from '../core/models';
import { NOTICES_URL } from '../core/notices';
import { References, SOURCES_URL } from '../core/references';
import { NoticeDocuments, formatSize } from '../documents/notice-documents';
import { ActionDialog } from '../notices/action-dialog';
import { FIELD_LABELS, TYPE_LABELS } from '../notices/labels';
import { NoticeActions } from '../notices/notice-actions';
import { NoticeHistory } from '../notices/notice-history';
import { Icon } from '../shared/icon';
import { IconName } from '../shared/icon-paths';

type Tab = 'fields' | 'checks' | 'documents' | 'history';

interface Check {
  ok: boolean;
  label: string;
  detail: string;
}

/** Examen d'un avis collecté : ce que la source a donné, les contrôles et les actions de revue. */
@Component({
  selector: 'app-collected-notice',
  imports: [ActionDialog, DatePipe, Icon, NoticeDocuments, NoticeHistory, RouterLink],
  templateUrl: './collected-notice.html',
  styleUrl: './collected-notice.css',
})
export class CollectedNotice extends NoticeActions {
  readonly id = input.required<string>();
  /** Le statut ou les documents de l'avis ont changé. */
  readonly changed = output<void>();

  protected readonly references = inject(References);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  protected readonly formatSize = formatSize;

  protected readonly resource = httpResource<Notice>(() => `${NOTICES_URL}/${this.id()}`);
  protected override readonly notice = computed(() =>
    this.resource.hasValue() ? this.resource.value() : null,
  );
  protected readonly loadError = computed(() => {
    const error = this.resource.error();
    return error ? toApiError(error) : null;
  });

  private readonly source = httpResource<Source>(() => {
    const id = this.notice()?.sourceId;
    return id ? `${SOURCES_URL}/${id}` : undefined;
  });
  protected readonly sourceInfo = computed(() =>
    this.source.hasValue() ? this.source.value() : null,
  );
  /** Rechargé à chaque nouvelle version de l'avis. */
  protected readonly history = httpResource<Page<NoticeEvent>>(() => {
    const notice = this.notice();
    return notice
      ? {
          url: `${NOTICES_URL}/${notice.id}/history`,
          params: { size: 100, sort: 'createdAt,desc' },
        }
      : undefined;
  });
  protected readonly events = computed(() =>
    this.history.hasValue() ? this.history.value().content : null,
  );
  private readonly duplicates = httpResource<NoticeDuplicate[]>(() => {
    const notice = this.notice();
    return notice ? `${NOTICES_URL}/${notice.id}/duplicates` : undefined;
  });
  protected readonly duplicateCount = computed(() =>
    this.duplicates.hasValue() ? this.duplicates.value().length : null,
  );

  private readonly documents = viewChild(NoticeDocuments);
  protected readonly files = computed(() => this.documents()?.documents() ?? null);

  /** Un autre avis s'ouvre sur ses informations. */
  protected readonly tab = linkedSignal<string, Tab>({
    source: this.id,
    computation: () => 'fields',
  });
  protected readonly tabs: { id: Tab; label: string; icon: IconName }[] = [
    { id: 'fields', label: 'Informations extraites', icon: 'file-text' },
    { id: 'checks', label: 'Vérification de la source', icon: 'shield-check' },
    { id: 'documents', label: 'Document (PDF)', icon: 'paperclip' },
    { id: 'history', label: 'Historique', icon: 'history' },
  ];

  protected readonly editable = computed(() =>
    ['BROUILLON', 'A_VERIFIER'].includes(this.notice()?.status ?? ''),
  );
  protected readonly missing = computed(() =>
    (this.notice()?.missingFields ?? []).map((field) => FIELD_LABELS[field] ?? field),
  );

  protected readonly fields = computed<{ icon: IconName; label: string; value: string | null }[]>(
    () => {
      const notice = this.notice();
      if (!notice) {
        return [];
      }
      const date = (value: string | null) =>
        value &&
        new Intl.DateTimeFormat('fr', { dateStyle: 'medium', timeZone: 'UTC' }).format(
          new Date(value),
        );
      return [
        { icon: 'file-text', label: 'Titre', value: notice.title },
        {
          icon: 'building-community',
          label: 'Organisme',
          value:
            notice.organizationName ??
            (notice.collectedOrganization && `${notice.collectedOrganization} (à rattacher)`),
        },
        { icon: 'briefcase', label: 'Type', value: notice.type && TYPE_LABELS[notice.type] },
        {
          icon: 'users',
          label: 'Nombre de postes',
          value: notice.positionCount?.toString() ?? null,
        },
        {
          icon: 'map-pin',
          label: 'Lieu',
          value:
            [notice.locality, this.references.countryName(notice.countryCode)]
              .filter(Boolean)
              .join(', ') || null,
        },
        {
          icon: 'calendar-event',
          label: 'Date de publication',
          value: date(notice.publicationDate),
        },
        { icon: 'calendar-due', label: 'Date limite', value: date(notice.deadline) },
        { icon: 'school', label: 'Profil / Diplôme', value: notice.educationLevel },
        {
          icon: 'category',
          label: 'Domaine',
          value: this.references.categoryName(notice.categoryCode),
        },
      ];
    },
  );

  /** Contrôles faits à partir des données : ils aident l'administrateur, sans décider à sa place. */
  protected readonly checks = computed<Check[]>(() => {
    const notice = this.notice();
    if (!notice) {
      return [];
    }
    const source = this.sourceInfo();
    const missing = this.missing();
    const today = new Date().toISOString().slice(0, 10);
    const duplicates = this.duplicateCount();
    return [
      {
        ok: !!source?.active && source.collectionAuthorized,
        label: 'Source autorisée',
        detail: !source
          ? 'Source non renseignée ou en cours de lecture.'
          : !source.active
            ? 'Cette source a été désactivée depuis.'
            : source.collectionAuthorized
              ? 'Active, et ouverte à la collecte assistée.'
              : 'La collecte assistée n’est plus autorisée pour cette source.',
      },
      {
        ok: !!notice.organizationName,
        label: 'Organisme reconnu',
        detail: `Cité par la source : ${notice.collectedOrganization ?? 'non indiqué'}. Rattaché à : ${notice.organizationName ?? 'aucun organisme'}.`,
      },
      {
        ok: !missing.length,
        label: 'Informations obligatoires',
        detail: missing.length ? `Il manque : ${missing.join(', ')}.` : 'Toutes renseignées.',
      },
      {
        ok: !!notice.deadline && notice.deadline >= today,
        label: 'Date limite',
        detail: !notice.deadline
          ? 'Non communiquée par la source.'
          : notice.deadline >= today
            ? 'À venir.'
            : 'Déjà passée : cet avis ne pourra pas être publié.',
      },
      {
        ok: duplicates === 0,
        label: 'Doublons possibles',
        detail:
          duplicates === null
            ? 'Recherche en cours ou indisponible.'
            : duplicates
              ? `${duplicates} avis à comparer.`
              : 'Aucun avis ressemblant.',
      },
    ];
  });

  protected override applied(action: NoticeAction, updated: Notice): void {
    super.applied(action, updated);
    this.resource.set(updated);
    this.changed.emit();
  }

  protected documentsChanged(): void {
    this.resource.reload();
    this.changed.emit();
  }

  protected download(file: NoticeDocument): void {
    void this.documents()?.download(file);
  }

  /** Flèches du clavier entre les onglets, selon le motif ARIA. */
  protected moveTab(event: KeyboardEvent): void {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key];
    if (step) {
      const index = this.tabs.findIndex(({ id }) => id === this.tab());
      const next = this.tabs[(index + step + this.tabs.length) % this.tabs.length].id;
      this.tab.set(next);
      this.host.querySelector<HTMLElement>(`#collected-tab-${next}`)?.focus();
    }
  }
}
