import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { COLLECTION_URL } from '../core/collection';
import { OfferImportResult } from '../core/models';
import { NoticeCounts } from '../core/notices';
import { References } from '../core/references';
import { TYPE_LABELS } from '../notices/labels';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { ListedOffer, formatInstructions, markdownFromHtml, readOfferList } from './offer-list';

/** Colle une liste d'offres, montre ce qui en est compris, puis crée un brouillon par offre retenue. */
@Component({
  selector: 'app-import-page',
  imports: [DatePipe, Icon, PageHeader, RouterLink],
  templateUrl: './import-page.html',
  styleUrl: './import-page.css',
})
export class ImportPage {
  private readonly http = inject(HttpClient);
  private readonly counts = inject(NoticeCounts);
  protected readonly references = inject(References);
  protected readonly typeLabels = TYPE_LABELS;

  protected readonly text = signal('');
  protected readonly sending = signal(false);
  protected readonly copied = signal(false);
  /** Offres écartées, résultats et erreurs, retrouvés par l'adresse de l'avis d'origine. */
  protected readonly excluded = signal<ReadonlySet<string>>(new Set());
  protected readonly results = signal<ReadonlyMap<string, OfferImportResult>>(new Map());
  protected readonly errors = signal<ReadonlyMap<string, string>>(new Map());

  /** Sans les pays et les catégories, la liste serait mal lue. */
  protected readonly ready = computed(
    () => this.references.countries().length > 0 && this.references.categories().length > 0,
  );
  protected readonly offers = computed(() =>
    this.ready() && this.text().trim()
      ? readOfferList(
          this.text(),
          this.references.countries(),
          this.references.categories(),
          new Date().toISOString().slice(0, 10),
        )
      : [],
  );
  protected readonly selected = computed(() =>
    this.offers().filter(
      ({ problems, request }) =>
        !problems.length &&
        !this.excluded().has(request.sourceUrl) &&
        !this.results().has(request.sourceUrl),
    ),
  );
  protected readonly created = computed(
    () => [...this.results().values()].filter(({ outcome }) => outcome === 'CREATED').length,
  );
  protected readonly instructions = computed(() =>
    formatInstructions(this.references.countries(), this.references.categories()),
  );

  /** Une réponse copiée à la souris perd l'adresse de ses liens dans le texte brut : elle est reprise du HTML. */
  protected paste(event: ClipboardEvent): void {
    const markdown = markdownFromHtml(event.clipboardData?.getData('text/html') ?? '');
    const field = event.target as HTMLTextAreaElement;
    if (markdown) {
      event.preventDefault();
      field.setRangeText(markdown, field.selectionStart, field.selectionEnd, 'end');
      this.text.set(field.value);
    }
  }

  protected toggle({ request }: ListedOffer): void {
    this.excluded.update((current) => {
      const next = new Set(current);
      if (!next.delete(request.sourceUrl)) {
        next.add(request.sourceUrl);
      }
      return next;
    });
  }

  /** Une offre refusée n'empêche pas les autres. Relancer ne renvoie que ce qui n'est pas enregistré. */
  protected async send(): Promise<void> {
    this.sending.set(true);
    this.errors.set(new Map());
    for (const { request } of this.selected()) {
      try {
        const result = await firstValueFrom(
          this.http.post<OfferImportResult>(`${COLLECTION_URL}/notices`, request),
        );
        this.results.update((current) => new Map(current).set(request.sourceUrl, result));
      } catch (error) {
        const failure = toApiError(error);
        this.errors.update((current) => new Map(current).set(request.sourceUrl, describe(failure)));
      }
    }
    this.sending.set(false);
    this.counts.refresh();
  }

  protected async copyInstructions(): Promise<void> {
    try {
      await navigator.clipboard.writeText(this.instructions());
      this.copied.set(true);
    } catch {
      // Presse-papiers refusé : le texte reste affiché et sélectionnable.
      this.copied.set(false);
    }
  }
}

function describe({ message, fields }: ApiError): string {
  const details = Object.values(fields);
  return details.length ? details.join(' ') : message;
}
