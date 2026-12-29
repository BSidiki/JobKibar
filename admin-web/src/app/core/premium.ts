import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { PremiumPlan, PremiumPlanRequest } from './models';

export const PLANS_URL = '/api/v1/admin/premium/plans';

/** Formules Premium. */
@Service()
export class Premium {
  private readonly http = inject(HttpClient);

  /** Crée la formule, ou la modifie si `id` est donné. */
  save(request: PremiumPlanRequest, id?: string): Observable<PremiumPlan> {
    return id
      ? this.http.put<PremiumPlan>(`${PLANS_URL}/${id}`, request)
      : this.http.post<PremiumPlan>(PLANS_URL, request);
  }
}
