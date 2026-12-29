import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, ElementRef, computed, inject, input, signal, viewChild } from '@angular/core';
import { RouterLink } from '@angular/router';
import { toApiError } from '../core/api-error';
import {
  Notice,
  NoticeAction,
  NoticeDocument,
  NoticeDuplicate,
  NoticeEvent,
  Page,
} from '../core/models';
import { NOTICES_URL } from '../core/notices';
import { References } from '../core/references';
import { NoticeDocuments, formatSize } from '../documents/notice-documents';
import { NoticeReports } from '../reports/notice-reports';
import { Flag } from '../shared/flag';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { ActionDialog } from './action-dialog';
import { FIELD_LABELS, LANGUAGE_LABELS, STATUS_LABELS, TYPE_LABELS, eventLabel } from './labels';
import { NoticeActions } from './notice-actions';
import { NoticeHistory } from './notice-history';
import { NoticeTranslation } from './notice-translation';
import { StatusBadge } from './status-badge';

type Tab = 'description' | 'documents' | 'translation' | 'history' | 'comments';

/** Relecture d'un avis, changements de statut et historique. */
@Component({
  selector: 'app-notice-detail-page',
  imports: [
    ActionDialog,
    DatePipe,
    Flag,
    Icon,
    NoticeDocuments,
    NoticeHistory,
    NoticeReports,
    NoticeTranslation,
    PageHeader,
    RouterLink,
    StatusBadge,
  ],
  templateUrl: './notice-detail-page.html',
  styleUrl: './notice-detail-page.css',
})
export class NoticeDetailPage extends NoticeActions {
  readonly id = input.required<string>();

  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
  protected readonly references = inject(References);
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly typeLabels = TYPE_LABELS;
  protected readonly languageLabels = LANGUAGE_LABELS;
  protected readonly eventLabel = eventLabel;
  protected readonly formatSize = formatSize;

  protected readonly resource = httpResource<Notice>(() => `${NOTICES_URL}/${this.id()}`);
  protected override readonly notice = computed(() =>
    this.resource.hasValue() ? this.resource.value() : null,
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

  /** Motifs et notes laissés à chaque changement de statut. */
  protected readonly comments = computed(() =>
    (this.events() ?? []).filter((event) => !!event.comment),
  );

  private readonly documents = viewChild(NoticeDocuments);
  protected readonly files = computed(() => this.documents()?.documents() ?? []);
  protected readonly tab = signal<Tab>('description');
  protected readonly tabs = computed<{ id: Tab; label: string; count?: number }[]>(() => [
    { id: 'description', label: 'Description' },
    { id: 'documents', label: 'Pièces jointes', count: this.files().length },
    { id: 'translation', label: 'Traduction' },
    { id: 'history', label: 'Historique' },
    { id: 'comments', label: 'Commentaires', count: this.comments().length },
  ]);

  /** Utile à la relecture seulement ; relancé à chaque version, car un titre corrigé change le résultat. */
  protected readonly duplicates = httpResource<NoticeDuplicate[]>(() => {
    const notice = this.notice();
    return notice && this.editable() ? `${NOTICES_URL}/${notice.id}/duplicates` : undefined;
  });
  protected readonly possibleDuplicates = computed(() =>
    this.duplicates.hasValue() ? this.duplicates.value() : [],
  );

  protected readonly loadError = computed(() => {
    const error = this.resource.error();
    return error ? toApiError(error) : null;
  });
  protected readonly editable = computed(() =>
    ['BROUILLON', 'A_VERIFIER'].includes(this.notice()?.status ?? ''),
  );
  protected readonly missing = computed(() =>
    (this.notice()?.missingFields ?? []).map((field) => FIELD_LABELS[field] ?? field),
  );

  protected override applied(action: NoticeAction, updated: Notice): void {
    super.applied(action, updated);
    this.resource.set(updated);
  }

  protected download(file: NoticeDocument): void {
    void this.documents()?.download(file);
  }

  /** Flèches du clavier entre les onglets, selon le motif ARIA. */
  protected moveTab(event: KeyboardEvent): void {
    const step = { ArrowRight: 1, ArrowLeft: -1 }[event.key];
    if (step) {
      const ids = this.tabs().map(({ id }) => id);
      const next = ids[(ids.indexOf(this.tab()) + step + ids.length) % ids.length];
      this.tab.set(next);
      this.host.querySelector<HTMLElement>(`#tab-${next}`)?.focus();
    }
  }

  protected reload(): void {
    this.actionError.set(null);
    this.resource.reload();
  }
}
