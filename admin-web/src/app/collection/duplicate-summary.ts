import { httpResource } from '@angular/common/http';
import { Component, computed } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DuplicatePair, Page } from '../core/models';
import { DUPLICATES_URL } from '../core/notices';
import { Icon } from '../shared/icon';

/** Premières paires d'avis à comparer. */
@Component({
  selector: 'app-duplicate-summary',
  imports: [Icon, RouterLink],
  template: `
    <section class="card" aria-labelledby="duplicates-title">
      <h2 id="duplicates-title">
        <app-icon name="copy" />Doublons détectés
        @if (page(); as result) {
          ({{ result.totalElements }})
        }
      </h2>
      @if (page(); as result) {
        <ul>
          @for (pair of result.content; track pair.first.id + pair.second.id) {
            <li>
              <app-icon name="file-text" />
              <div>
                <strong>{{ pair.first.title }}</strong>
                <span>{{
                  pair.samePage ? 'Même page d’origine' : 'Titres proches à ' + pair.likeness + ' %'
                }}</span>
              </div>
              <span class="badge tone-gold">À traiter</span>
            </li>
          } @empty {
            <li class="none">Aucun doublon à traiter.</li>
          }
        </ul>
        @if (result.totalElements) {
          <a class="button" routerLink="/doublons"
            ><app-icon name="search" />Voir tous les doublons</a
          >
        }
      } @else {
        <p class="muted">{{ resource.error() ? 'Doublons indisponibles.' : 'Chargement…' }}</p>
      }
    </section>
  `,
  styles: `
    h2 {
      display: flex;
      align-items: center;
      gap: 0.6rem;
    }
    h2 app-icon {
      color: var(--accent);
      font-size: 1.4rem;
    }
    ul {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: 0.5rem;
      margin: 0 0 1rem;
      padding: 0;
      list-style: none;
    }
    li {
      display: flex;
      align-items: center;
      gap: 0.7rem;
      padding: 0.5rem 0.7rem;
      font-size: 0.875rem;
      background: #fffbf0;
      border-radius: var(--radius);
    }
    li.none {
      background: none;
    }
    li app-icon {
      color: #e79a00;
      font-size: 1.4rem;
    }
    li div {
      flex: 1;
      min-width: 0;
    }
    li strong {
      display: block;
      overflow: hidden;
      text-overflow: ellipsis;
      white-space: nowrap;
    }
    .button {
      width: 100%;
      color: var(--accent);
      border-color: var(--accent);
    }
  `,
})
export class DuplicateSummary {
  protected readonly resource = httpResource<Page<DuplicatePair>>(() => ({
    url: DUPLICATES_URL,
    params: { size: 3 },
  }));
  protected readonly page = computed(() =>
    this.resource.hasValue() ? this.resource.value() : null,
  );
}
