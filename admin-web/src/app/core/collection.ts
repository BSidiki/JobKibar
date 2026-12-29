import { httpResource } from '@angular/common/http';
import { Service, computed, inject } from '@angular/core';
import { CollectionOverview, ReferenceUsage } from './models';
import { Session } from './session';

export const COLLECTION_URL = '/api/v1/admin/collection';

/** Chiffres de la collecte et des référentiels, partagés entre leurs pages. */
@Service()
export class CollectionReport {
  private readonly session = inject(Session);
  private readonly overviewResource = httpResource<CollectionOverview>(() =>
    this.session.canManageNotices() ? COLLECTION_URL : undefined,
  );
  private readonly usageResource = httpResource<ReferenceUsage>(() =>
    this.session.canManageNotices() ? `${COLLECTION_URL}/usage` : undefined,
  );

  /** Absent tant qu'il est inconnu. */
  readonly overview = computed(() =>
    this.overviewResource.hasValue() ? this.overviewResource.value() : null,
  );
  readonly usage = computed(() =>
    this.usageResource.hasValue() ? this.usageResource.value() : null,
  );
  readonly failed = computed(() => !!this.overviewResource.error() || !!this.usageResource.error());

  /** Sans effet sur une première lecture encore en cours. */
  refresh(): void {
    this.overviewResource.reload();
    this.usageResource.reload();
  }
}
