import { httpResource } from '@angular/common/http';
import { Directive, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { CollectionReport } from '../core/collection';
import { Flash } from '../core/flash';
import { Page } from '../core/models';
import { References } from '../core/references';
import { pageIndex, withoutEmpty } from '../shared/list-params';

interface Item {
  id: string;
  name: string;
  active: boolean;
}

const ACTIVE: Record<string, boolean> = { actif: true, desactive: false };

/** Comportement commun aux listes d'organismes et de sources. Les filtres vivent dans l'adresse. */
@Directive()
export abstract class ReferenceList<T extends Item> {
  readonly q = input<string>();
  readonly countryId = input<string>();
  readonly etat = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  protected abstract readonly url: string;
  protected abstract sendActive(id: string, active: boolean): Observable<T>;

  protected readonly references = inject(References);
  private readonly router = inject(Router);
  private readonly flash = inject(Flash);
  protected readonly report = inject(CollectionReport);

  protected readonly filtered = computed(() => !!(this.q() || this.countryId() || this.etat()));
  protected readonly items = httpResource<Page<T>>(() => ({
    url: this.url,
    params: withoutEmpty({
      q: this.q(),
      countryId: this.countryId(),
      active: ACTIVE[this.etat() ?? ''],
      sort: 'name',
      page: pageIndex(this.page()),
    }),
  }));
  /** Garde la page précédente à l'écran pendant le chargement de la suivante. */
  protected readonly shown = linkedSignal<Page<T> | undefined, Page<T> | undefined>({
    source: () => (this.items.hasValue() ? this.items.value() : undefined),
    computation: (loaded, previous) => loaded ?? previous?.value,
  });
  protected readonly loadError = computed(() => {
    const error = this.items.error();
    return error ? toApiError(error) : null;
  });

  protected readonly filtersOpen = linkedSignal(() => !!(this.countryId() || this.etat()));
  protected readonly creating = signal(false);
  protected readonly editing = signal<T | null>(null);
  protected readonly deactivating = signal<T | null>(null);
  protected readonly pending = signal(false);
  protected readonly deactivationError = signal<string | null>(null);

  /** Tout changement de filtre ramène à la première page. */
  protected filter(params: Record<string, string>): void {
    const queryParams = Object.fromEntries(
      Object.entries(params).map(([name, value]) => [name, value.trim() || null]),
    );
    void this.router.navigate([], {
      queryParams: { ...queryParams, page: null },
      queryParamsHandling: 'merge',
    });
  }

  protected onSaved(item: T): void {
    this.flash.success(
      this.editing()
        ? `Modification de « ${item.name} » enregistrée.`
        : `Ajout de « ${item.name} » enregistré.`,
    );
    this.closeForm();
    this.items.reload();
    this.report.refresh();
  }

  protected closeForm(): void {
    this.creating.set(false);
    this.editing.set(null);
  }

  protected askDeactivation(item: T): void {
    this.deactivationError.set(null);
    this.deactivating.set(item);
  }

  protected async deactivate(item: T): Promise<void> {
    this.deactivationError.set(null);
    const error = await this.setActive(item, false);
    if (error) {
      this.deactivationError.set(error);
    } else {
      this.deactivating.set(null);
    }
  }

  /** Sans confirmation : une réactivation ne retire rien et s'annule aussitôt. */
  protected async reactivate(item: T): Promise<void> {
    const error = await this.setActive(item, true);
    if (error) {
      this.flash.error(error);
    }
  }

  /** Renvoie le message d'erreur, ou null si le changement est enregistré. */
  private async setActive(item: T, active: boolean): Promise<string | null> {
    if (this.pending()) {
      return null;
    }
    this.pending.set(true);
    try {
      const { name } = await firstValueFrom(this.sendActive(item.id, active));
      this.flash.success(
        `${active ? 'Réactivation' : 'Désactivation'} de « ${name} » enregistrée.`,
      );
      this.items.reload();
      this.report.refresh();
      return null;
    } catch (error) {
      return toApiError(error).message;
    } finally {
      this.pending.set(false);
    }
  }
}
