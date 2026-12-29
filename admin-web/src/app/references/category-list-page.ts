import { Component, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { CollectionReport } from '../core/collection';
import { Flash } from '../core/flash';
import { Reference } from '../core/models';
import { References } from '../core/references';
import { ActiveBadge } from '../shared/active-badge';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { Icon } from '../shared/icon';
import { CategoryDialog } from './category-dialog';
import { ReferencesFrame } from './references-frame';

/** Catégories de métiers, choisies à la saisie d'un avis et par les candidats. */
@Component({
  selector: 'app-category-list-page',
  imports: [ActiveBadge, CategoryDialog, ConfirmDialog, Icon, ReferencesFrame],
  template: `
    <app-references-frame>
      <button action type="button" class="button danger" (click)="creating.set(true)">
        <app-icon name="plus" />Nouvelle catégorie
      </button>
      <section class="card panel" aria-labelledby="list-title">
        <div class="panel-head">
          <h2 id="list-title">
            <app-icon name="stack-2" />Catégories ({{ references.categories().length }})
          </h2>
        </div>
        @if (references.failed()) {
          <div class="alert" role="alert">
            Les catégories n'ont pas pu être chargées.
            <button type="button" class="button quiet" (click)="references.retry()">
              Réessayer
            </button>
          </div>
        }
        <div class="list">
          <table>
            <thead>
              <tr>
                <th scope="col">Catégorie</th>
                <th scope="col">Nom anglais</th>
                <th scope="col">Offres en ligne</th>
                <th scope="col">Avis au total</th>
                <th scope="col">Statut</th>
                <th scope="col">Actions</th>
              </tr>
            </thead>
            <tbody>
              @for (item of references.categories(); track item.id) {
                <tr>
                  <td class="title">
                    <span class="name">{{ item.nameFr }}</span>
                  </td>
                  <td data-label="Nom anglais">{{ item.nameEn }}</td>
                  <td data-label="Offres en ligne">{{ usage().get(item.id)?.published ?? '–' }}</td>
                  <td data-label="Avis au total">{{ usage().get(item.id)?.notices ?? '–' }}</td>
                  <td data-label="Statut"><app-active-badge feminine [active]="item.active" /></td>
                  <td class="actions">
                    <button
                      type="button"
                      class="icon-button"
                      title="Modifier"
                      [attr.aria-label]="'Modifier ' + item.nameFr"
                      (click)="editing.set(item)"
                    >
                      <app-icon name="pencil" />
                    </button>
                    @if (item.active) {
                      <button
                        type="button"
                        class="icon-button danger"
                        title="Désactiver"
                        [attr.aria-label]="'Désactiver ' + item.nameFr"
                        (click)="error.set(null); deactivating.set(item)"
                      >
                        <app-icon name="circle-x" />
                      </button>
                    } @else {
                      <button
                        type="button"
                        class="icon-button"
                        title="Réactiver"
                        [attr.aria-label]="'Réactiver ' + item.nameFr"
                        [disabled]="pending()"
                        (click)="reactivate(item)"
                      >
                        <app-icon name="circle-check" />
                      </button>
                    }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>
    </app-references-frame>

    @if (creating()) {
      <app-category-dialog (saved)="saved($event)" (closed)="close()" />
    } @else if (editing(); as item) {
      <app-category-dialog [category]="item" (saved)="saved($event)" (closed)="close()" />
    } @else if (deactivating(); as item) {
      <app-confirm-dialog
        [heading]="'Désactiver « ' + item.nameFr + ' » ?'"
        action="Désactiver"
        [pending]="pending()"
        [error]="error()"
        (confirmed)="deactivate(item)"
        (closed)="close()"
      >
        <p>
          Elle ne sera plus proposée à la saisie d'un avis ni aux candidats. Les avis existants la
          gardent et ceux qui sont publiés restent en ligne. Vous pourrez la réactiver.
        </p>
      </app-confirm-dialog>
    }
  `,
  styleUrls: ['../shared/list.css', './reference-list.css'],
})
export class CategoryListPage {
  protected readonly references = inject(References);
  private readonly report = inject(CollectionReport);
  private readonly flash = inject(Flash);

  protected readonly usage = computed(
    () => new Map(this.report.usage()?.categories.map((item) => [item.categoryId, item]) ?? []),
  );
  protected readonly creating = signal(false);
  protected readonly editing = signal<Reference | null>(null);
  protected readonly deactivating = signal<Reference | null>(null);
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  protected saved(item: Reference): void {
    this.changed(`Catégorie « ${item.nameFr} » enregistrée.`);
  }

  protected close(): void {
    this.creating.set(false);
    this.editing.set(null);
    this.deactivating.set(null);
  }

  protected async deactivate(item: Reference): Promise<void> {
    this.error.set(await this.setActive(item, false));
  }

  /** Sans confirmation : une réactivation ne retire rien et s'annule aussitôt. */
  protected async reactivate(item: Reference): Promise<void> {
    const error = await this.setActive(item, true);
    if (error) {
      this.flash.error(error);
    }
  }

  /** Renvoie le message d'erreur, ou null si le changement est enregistré. */
  private async setActive(item: Reference, active: boolean): Promise<string | null> {
    if (this.pending()) {
      return null;
    }
    this.pending.set(true);
    try {
      await firstValueFrom(this.references.setCategoryActive(item.id, active));
      this.changed(
        `${active ? 'Réactivation' : 'Désactivation'} de « ${item.nameFr} » enregistrée.`,
      );
      return null;
    } catch (error) {
      return toApiError(error).message;
    } finally {
      this.pending.set(false);
    }
  }

  private changed(message: string): void {
    this.flash.success(message);
    this.close();
    this.references.reloadCategories();
    this.report.refresh();
  }
}
