import { DecimalPipe } from '@angular/common';
import { Component, computed, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Page } from '../core/models';
import { Icon } from './icon';

/** Position dans la liste et liens vers les autres pages de l'adresse actuelle, filtres conservés. */
@Component({
  selector: 'app-pagination',
  imports: [DecimalPipe, Icon, RouterLink],
  template: `
    <p>
      Affichage de {{ first() | number }} à {{ first() + page().content.length - 1 | number }} sur
      {{ page().totalElements | number }}
    </p>
    @if (page().totalPages > 1) {
      <nav aria-label="Pages">
        @if (page().page > 0) {
          <a
            class="step"
            aria-label="Page précédente"
            [routerLink]="[]"
            [queryParams]="{ page: page().page }"
            queryParamsHandling="merge"
            ><app-icon name="chevron-left"
          /></a>
        }
        @for (item of numbers(); track $index) {
          @if (item) {
            <a
              [routerLink]="[]"
              [queryParams]="{ page: item }"
              queryParamsHandling="merge"
              [attr.aria-label]="'Page ' + item"
              [attr.aria-current]="item === page().page + 1 ? 'page' : null"
              >{{ item }}</a
            >
          } @else {
            <span aria-hidden="true">…</span>
          }
        }
        @if (page().page + 1 < page().totalPages) {
          <a
            class="step"
            aria-label="Page suivante"
            [routerLink]="[]"
            [queryParams]="{ page: page().page + 2 }"
            queryParamsHandling="merge"
            ><app-icon name="chevron-right"
          /></a>
        }
      </nav>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 0.75rem 1.5rem;
      margin-top: 1rem;
    }
    p {
      margin: 0;
    }
    nav {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.25rem;
    }
    a,
    span {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      min-width: 2.1rem;
      height: 2.1rem;
      padding: 0 0.4rem;
      color: var(--ink);
      font-weight: 600;
      text-decoration: none;
      border-radius: var(--radius);
    }
    a:hover {
      background: var(--primary-soft);
    }
    .step {
      background: var(--surface);
      border: 1px solid var(--line);
    }
    [aria-current] {
      color: #fff;
      background: var(--primary);
    }
    [aria-current]:hover {
      background: var(--primary);
    }
  `,
})
export class Pagination {
  readonly page = input.required<Page<unknown>>();
  protected readonly first = computed(() => this.page().page * this.page().size + 1);
  protected readonly numbers = computed(() =>
    pageNumbers(this.page().page + 1, this.page().totalPages),
  );
}

/** Première page, dernière page et voisines de la page actuelle ; 0 marque un saut. */
export function pageNumbers(current: number, total: number): number[] {
  const shown = Array.from({ length: total }, (_, index) => index + 1).filter(
    (page) => page === 1 || page === total || Math.abs(page - current) <= 1,
  );
  return shown.flatMap((page, index) =>
    index > 0 && page - shown[index - 1] > 1 ? [0, page] : [page],
  );
}
