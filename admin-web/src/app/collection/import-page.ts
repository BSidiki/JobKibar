import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, computed, effect, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { COLLECTION_URL } from '../core/collection';
import {
  OfferImport,
  OfferImportResult,
  OfferReferenceChoice,
  OfferReferences,
} from '../core/models';
import { NoticeCounts } from '../core/notices';
import { References } from '../core/references';
import { TYPE_LABELS } from '../notices/labels';
import { Icon } from '../shared/icon';
import { withoutEmpty } from '../shared/list-params';
import { PageHeader } from '../shared/page-header';
import { ImportedList } from './imported-list';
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

  private readonly list = inject(ImportedList);
  protected readonly text = this.list.text;
  protected readonly excluded = this.list.excluded;
  protected readonly results = this.list.results;
  protected readonly sending = signal(false);
  protected readonly copied = signal(false);
  /** Refus de l'API, par adresse de l'avis d'origine. */
  protected readonly errors = signal<ReadonlyMap<string, string>>(new Map());

  /** Fiches trouvées, par organisme, pays et adresse : la même offre n'est cherchée qu'une fois. */
  private readonly matches = signal<ReadonlyMap<string, OfferReferences>>(new Map());
  protected readonly matchFailed = signal(false);
  /** Choix de l'administrateur, par la même clé : CREATE, NONE ou l'identifiant d'un organisme. */
  private readonly organizationChoices = signal<ReadonlyMap<string, string>>(new Map());
  private readonly refusedSources = signal<ReadonlySet<string>>(new Set());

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
  protected readonly summary = computed(() => {
    const count = (wanted: OfferImportResult['outcome']) =>
      [...this.results().values()].filter(({ outcome }) => outcome === wanted).length;
    const plural = (number: number, one: string, many: string) =>
      number ? `${number} ${number > 1 ? many : one}` : null;
    return [
      plural(count('CREATED'), 'brouillon créé', 'brouillons créés'),
      plural(count('COMPLETED'), 'brouillon complété', 'brouillons complétés'),
      plural(count('ALREADY_KNOWN'), 'offre déjà connue', 'offres déjà connues'),
    ]
      .filter(Boolean)
      .join(', ');
  });
  protected readonly instructions = computed(() =>
    formatInstructions(this.references.countries(), this.references.categories()),
  );

  /** Tant qu'une offre retenue n'a pas été rapprochée des fiches, son organisme ne peut pas être décidé. */
  protected readonly matching = computed(() =>
    this.selected().some(({ request }) => !this.matchOf(request)),
  );

  constructor() {
    effect((onCleanup) => {
      const missing = new Map(
        this.offers()
          .filter(({ problems, request }) => !problems.length && !this.matchOf(request))
          .map(({ request }) => [matchKey(request), request]),
      );
      if (missing.size && !this.matchFailed()) {
        // Laisse finir la frappe avant de chercher.
        const timer = setTimeout(() => void this.match([...missing.values()]), 300);
        onCleanup(() => clearTimeout(timer));
      }
    });
  }

  protected matchOf(request: OfferImport): OfferReferences | undefined {
    return this.matches().get(matchKey(request));
  }

  /** Une fiche proche oblige à choisir : en créer une autre serait peut-être un doublon. */
  protected organizationChoice(request: OfferImport): string {
    const found = this.matchOf(request);
    return (
      this.organizationChoices().get(matchKey(request)) ??
      (found?.newOrganization && !found.similarOrganizations.length ? 'CREATE' : 'NONE')
    );
  }

  protected chooseOrganization(request: OfferImport, choice: string): void {
    this.organizationChoices.update((current) => new Map(current).set(matchKey(request), choice));
  }

  protected createsSource(request: OfferImport): boolean {
    return !!this.matchOf(request)?.newSource && !this.refusedSources().has(matchKey(request));
  }

  protected toggleSource(request: OfferImport): void {
    this.refusedSources.update((current) => toggled(current, matchKey(request)));
  }

  private async match(requests: OfferImport[]): Promise<void> {
    await Promise.all(
      requests.map(async (request) => {
        try {
          const found = await firstValueFrom(
            this.http.get<OfferReferences>(`${COLLECTION_URL}/references`, {
              params: withoutEmpty({
                organizationName: request.organizationName ?? undefined,
                countryCode: request.countryCode ?? undefined,
                sourceUrl: request.sourceUrl,
              }),
            }),
          );
          this.matches.update((current) => new Map(current).set(matchKey(request), found));
        } catch {
          this.matchFailed.set(true);
        }
      }),
    );
  }

  private choiceOf(request: OfferImport): OfferReferenceChoice {
    const choice = this.organizationChoice(request);
    return {
      organizationId: ['CREATE', 'NONE'].includes(choice) ? null : choice,
      createOrganization: choice === 'CREATE',
      createSource: this.createsSource(request),
    };
  }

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

  protected clear(): void {
    this.list.clear();
    this.errors.set(new Map());
  }

  protected toggle({ request }: ListedOffer): void {
    this.excluded.update((current) => toggled(current, request.sourceUrl));
  }

  /** Une offre refusée n'empêche pas les autres. Relancer ne renvoie que ce qui n'est pas enregistré. */
  protected async send(): Promise<void> {
    this.sending.set(true);
    this.errors.set(new Map());
    for (const { request } of this.selected()) {
      try {
        const result = await firstValueFrom(
          this.http.post<OfferImportResult>(`${COLLECTION_URL}/notices`, {
            ...request,
            ...this.choiceOf(request),
          }),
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

function matchKey({ organizationName, countryCode, sourceUrl }: OfferImport): string {
  return JSON.stringify([organizationName, countryCode, sourceUrl]);
}

function toggled(set: ReadonlySet<string>, value: string): ReadonlySet<string> {
  const next = new Set(set);
  if (!next.delete(value)) {
    next.add(value);
  }
  return next;
}
