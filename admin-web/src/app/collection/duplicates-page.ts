import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { CollectionReport } from '../core/collection';
import { Flash } from '../core/flash';
import { DuplicatePair, Notice, Page } from '../core/models';
import { DUPLICATES_URL, NoticeCounts, Notices } from '../core/notices';
import { TYPE_LABELS } from '../notices/labels';
import { StatusBadge } from '../notices/status-badge';
import { References } from '../core/references';
import { ReferencesFrame } from '../references/references-frame';
import { Icon } from '../shared/icon';
import { pageIndex } from '../shared/list-params';
import { Pagination } from '../shared/pagination';
import { MergeDialog } from './merge-dialog';

/** Avis qui décrivent peut-être la même offre : à comparer, puis à fusionner ou à garder tous les deux. */
@Component({
  selector: 'app-duplicates-page',
  imports: [DatePipe, Icon, MergeDialog, Pagination, ReferencesFrame, RouterLink, StatusBadge],
  template: `
    <app-references-frame>
      <section class="card" aria-labelledby="list-title">
        <h2 id="list-title">
          <app-icon name="copy" />Doublons détectés
          @if (shown(); as result) {
            ({{ result.totalElements }})
          }
        </h2>
        <p class="muted">
          Même page d’origine, ou titres proches sans contradiction de pays ni d’organisme. Rien
          n’est écarté sans votre décision.
        </p>
        @if (error(); as failure) {
          <div class="alert" role="alert">
            {{ failure.message }}
            <button type="button" class="button quiet" (click)="pairs.reload()">Réessayer</button>
          </div>
        } @else if (shown(); as result) {
          <ul [class.loading]="pairs.isLoading()">
            @for (pair of result.content; track pair.first.id + pair.second.id) {
              <li>
                <details [open]="$first">
                  <summary>
                    <app-icon name="chevron-right" />
                    <span class="text">
                      <strong>{{ pair.first.title }}</strong>
                      <span>{{ reason(pair) }}</span>
                    </span>
                    <span class="badge tone-gold">À traiter</span>
                  </summary>
                  <div class="scroll">
                    <table>
                      <thead>
                        <tr>
                          <td></td>
                          @for (notice of [pair.first, pair.second]; track notice.id) {
                            <th scope="col">
                              <a [routerLink]="['/avis', notice.id]">{{ notice.title }}</a>
                            </th>
                          }
                        </tr>
                      </thead>
                      <tbody>
                        <tr>
                          <th scope="row">Statut</th>
                          <td><app-status-badge [status]="pair.first.status" /></td>
                          <td><app-status-badge [status]="pair.second.status" /></td>
                        </tr>
                        @for (row of compare(pair); track row.label) {
                          <tr [class.different]="row.first !== row.second">
                            <th scope="row">{{ row.label }}</th>
                            <td>{{ row.first }}</td>
                            <td>{{ row.second }}</td>
                          </tr>
                        }
                        <tr>
                          <th scope="row">Ajouté le</th>
                          <td>{{ pair.first.createdAt | date: 'd MMM y' }}</td>
                          <td>{{ pair.second.createdAt | date: 'd MMM y' }}</td>
                        </tr>
                      </tbody>
                    </table>
                  </div>
                  <div class="buttons">
                    <button
                      type="button"
                      class="button primary"
                      [disabled]="pending()"
                      (click)="merging.set(pair)"
                    >
                      <app-icon name="git-merge" />Fusionner
                    </button>
                    <button
                      type="button"
                      class="button"
                      [disabled]="pending()"
                      (click)="ignore(pair)"
                    >
                      Ignorer
                    </button>
                    <span class="muted">« Ignorer » garde les deux avis.</span>
                  </div>
                </details>
              </li>
            } @empty {
              <li class="none muted">
                {{
                  result.totalElements ? 'Cette page n’existe plus.' : 'Aucun doublon à traiter.'
                }}
              </li>
            }
          </ul>
          @if (result.content.length) {
            <app-pagination [page]="result" />
          }
        } @else {
          <p class="muted" role="status">Chargement…</p>
        }
      </section>
    </app-references-frame>
    @if (merging(); as pair) {
      <app-merge-dialog [pair]="pair" (done)="merged()" (closed)="merging.set(null)" />
    }
  `,
  styles: `
    details,
    li {
      min-width: 0;
    }
    h2 {
      display: flex;
      align-items: center;
      gap: 0.6rem;
      margin-bottom: 0.4rem;
    }
    h2 app-icon {
      color: var(--accent);
      font-size: 1.5rem;
    }
    ul {
      display: grid;
      gap: 0.75rem;
      margin: 0;
      padding: 0;
      list-style: none;
    }
    ul.loading {
      opacity: 0.6;
    }
    details {
      border: 1px solid var(--line);
      border-radius: 10px;
    }
    summary {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.75rem 1rem;
      cursor: pointer;
      list-style: none;
    }
    summary::-webkit-details-marker {
      display: none;
    }
    details[open] summary app-icon {
      transform: rotate(90deg);
    }
    .text {
      flex: 1;
      min-width: 0;
      overflow-wrap: anywhere;
    }
    .text strong,
    .text span {
      display: block;
    }
    .text span {
      color: var(--muted);
      font-size: 0.875rem;
    }
    .scroll {
      overflow-x: auto;
      border-top: 1px solid var(--line);
    }
    table {
      width: 100%;
      min-width: 34rem;
      border-collapse: collapse;
      table-layout: fixed;
    }
    th,
    td {
      padding: 0.45rem 1rem;
      text-align: left;
      overflow-wrap: anywhere;
    }
    thead td {
      width: 11rem;
    }
    tbody th {
      font-weight: 600;
    }
    tbody tr {
      border-top: 1px solid var(--line);
    }
    @media (max-width: 40rem) {
      summary,
      .buttons {
        padding-inline: 0.7rem;
      }
      table {
        min-width: 0;
        font-size: 0.8125rem;
      }
      th,
      td {
        padding: 0.45rem 0.5rem;
      }
      thead td {
        width: 5.2rem;
      }
    }
    .different td {
      background: #fff8e2;
    }
    .buttons {
      align-items: center;
      padding: 0.9rem 1rem;
      border-top: 1px solid var(--line);
    }
    .none {
      padding: 1.5rem;
      text-align: center;
    }
  `,
})
export class DuplicatesPage {
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  private readonly references = inject(References);
  private readonly service = inject(Notices);
  private readonly report = inject(CollectionReport);
  private readonly counts = inject(NoticeCounts);
  private readonly flash = inject(Flash);

  protected readonly pairs = httpResource<Page<DuplicatePair>>(() => ({
    url: DUPLICATES_URL,
    params: { page: pageIndex(this.page()) },
  }));
  /** Garde la page précédente à l'écran pendant le chargement de la suivante. */
  protected readonly shown = linkedSignal<
    Page<DuplicatePair> | undefined,
    Page<DuplicatePair> | undefined
  >({
    source: () => (this.pairs.hasValue() ? this.pairs.value() : undefined),
    computation: (loaded, previous) => loaded ?? previous?.value,
  });
  protected readonly error = computed(() => {
    const error = this.pairs.error();
    return error ? toApiError(error) : null;
  });
  protected readonly merging = signal<DuplicatePair | null>(null);
  protected readonly pending = signal(false);

  protected reason(pair: DuplicatePair): string {
    return pair.samePage
      ? 'Même page d’origine'
      : `Titres proches à ${pair.likeness} % : « ${pair.second.title} »`;
  }

  protected compare({ first, second }: DuplicatePair) {
    const rows: [string, (notice: Notice) => string | number | null][] = [
      ['Organisme', (notice) => notice.organizationName ?? notice.collectedOrganization],
      ['Pays', (notice) => this.references.countryName(notice.countryCode)],
      ['Type', (notice) => notice.type && TYPE_LABELS[notice.type]],
      ['Source', (notice) => notice.sourceName],
      ['Lien d’origine', (notice) => notice.sourceUrl],
      ['Date limite', (notice) => notice.deadline && day(notice.deadline)],
      ['Nombre de postes', (notice) => notice.positionCount],
      ['Localité', (notice) => notice.locality],
    ];
    return rows.map(([label, read]) => ({
      label,
      first: read(first) ?? 'Non renseigné',
      second: read(second) ?? 'Non renseigné',
    }));
  }

  protected async ignore({ first, second }: DuplicatePair): Promise<void> {
    if (this.pending()) {
      return;
    }
    this.pending.set(true);
    try {
      await firstValueFrom(this.service.markDistinct(first.id, second.id));
      this.flash.success('Les deux avis sont gardés. Ils ne seront plus proposés comme doublons.');
      this.refresh();
    } catch (error) {
      this.flash.error(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }

  protected merged(): void {
    this.merging.set(null);
    this.flash.success('Doublon écarté. L’autre avis est gardé.');
    this.counts.refresh();
    this.refresh();
  }

  private refresh(): void {
    this.pairs.reload();
    this.report.refresh();
  }
}

const day = (value: string) =>
  new Intl.DateTimeFormat('fr', { dateStyle: 'medium', timeZone: 'UTC' }).format(new Date(value));
