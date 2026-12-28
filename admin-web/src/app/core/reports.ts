import { HttpClient, httpResource } from '@angular/common/http';
import { Service, computed, inject } from '@angular/core';
import { Observable, tap } from 'rxjs';
import { Page, Report, ReportHandling } from './models';
import { Session } from './session';

export const REPORTS_URL = '/api/v1/admin/reports';

/** Signalements des visiteurs. */
@Service()
export class Reports {
  private readonly http = inject(HttpClient);
  private readonly session = inject(Session);
  private readonly pending = httpResource<Page<Report>>(() =>
    this.session.canManageNotices() && !this.session.mustChangePassword()
      ? { url: REPORTS_URL, params: { status: 'A_TRAITER', size: 1 } }
      : undefined,
  );

  /** Nombre de signalements à traiter ; 0 tant qu'il est inconnu. */
  readonly pendingCount = computed(() =>
    this.pending.hasValue() ? this.pending.value().totalElements : 0,
  );

  refreshCount(): void {
    this.pending.reload();
  }

  handle(request: ReportHandling): Observable<void> {
    return this.http
      .post<void>(`${REPORTS_URL}/handling`, request)
      .pipe(tap(() => this.refreshCount()));
  }
}
