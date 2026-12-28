import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Page } from '../core/models';

/** Liens vers les pages voisines de l'adresse actuelle, filtres conservés. */
@Component({
  selector: 'app-pagination',
  imports: [RouterLink],
  template: `
    @if (page().totalPages > 1) {
      <nav aria-label="Pages">
        @if (page().page > 0) {
          <a
            class="button"
            [routerLink]="[]"
            [queryParams]="{ page: page().page }"
            queryParamsHandling="merge"
            >Précédent</a
          >
        }
        <span>Page {{ page().page + 1 }} sur {{ page().totalPages }}</span>
        @if (page().page + 1 < page().totalPages) {
          <a
            class="button"
            [routerLink]="[]"
            [queryParams]="{ page: page().page + 2 }"
            queryParamsHandling="merge"
            >Suivant</a
          >
        }
      </nav>
    }
  `,
  styles: `
    nav {
      display: flex;
      align-items: center;
      justify-content: center;
      gap: 1rem;
      margin-top: 1.25rem;
    }
  `,
})
export class Pagination {
  readonly page = input.required<Page<unknown>>();
}
