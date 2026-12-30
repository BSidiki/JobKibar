import { Service, inject, linkedSignal } from '@angular/core';
import { OfferImportResult } from '../core/models';
import { Session } from '../core/session';

/**
 * Liste en cours d'import. Elle survit à un changement de page, car chaque brouillon se complète sur la sienne, mais
 * pas à un changement de compte. Offres et résultats sont retrouvés par l'adresse de l'avis d'origine.
 */
@Service()
export class ImportedList {
  private readonly session = inject(Session);

  readonly text = this.ofAccount(() => '');
  readonly excluded = this.ofAccount<ReadonlySet<string>>(() => new Set());
  readonly results = this.ofAccount<ReadonlyMap<string, OfferImportResult>>(() => new Map());

  clear(): void {
    this.text.set('');
    this.excluded.set(new Set());
    this.results.set(new Map());
  }

  private ofAccount<T>(empty: () => T) {
    return linkedSignal<string | undefined, T>({
      source: () => this.session.user()?.id,
      computation: empty,
    });
  }
}
