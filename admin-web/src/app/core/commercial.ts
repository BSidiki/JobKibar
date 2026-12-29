import { HttpClient, httpResource } from '@angular/common/http';
import { Service, Signal, computed, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { toApiError } from './api-error';
import { CommercialReport } from './models';

export const COMMERCIAL_URL = '/api/v1/admin/commercial';
export const PAYMENTS_URL = '/api/v1/admin/payments';
export const SUBSCRIPTIONS_URL = '/api/v1/admin/premium/subscriptions';

@Service()
export class Commercial {
  private readonly http = inject(HttpClient);

  exportPayments(params: Record<string, string | number | boolean>): Observable<Blob> {
    return this.http.get(`${PAYMENTS_URL}/export`, { params, responseType: 'blob' });
  }
}

/** Chiffres commerciaux d'une période. À appeler à la construction d'une page. */
export function commercialReport(period: Signal<{ from: string; to: string }>) {
  const resource = httpResource<CommercialReport>(() => ({
    url: COMMERCIAL_URL,
    params: { ...period() },
  }));
  return {
    value: computed(() => (resource.hasValue() ? resource.value() : undefined)),
    error: computed(() => {
      const error = resource.error();
      return error ? toApiError(error) : null;
    }),
    reload: () => resource.reload(),
  };
}
