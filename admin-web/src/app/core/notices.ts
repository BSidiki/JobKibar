import { HttpClient, httpResource } from '@angular/common/http';
import { Service, computed, inject } from '@angular/core';
import { Observable } from 'rxjs';
import {
  Notice,
  NoticeAction,
  NoticeRequest,
  NoticeStatus,
  Translation,
  TranslationRequest,
} from './models';
import { Session } from './session';

export const NOTICES_URL = '/api/v1/admin/notices';
export const DUPLICATES_URL = `${NOTICES_URL}/duplicates`;
export const translationUrl = (noticeId: string) => `${NOTICES_URL}/${noticeId}/translation`;

@Service()
export class Notices {
  private readonly http = inject(HttpClient);

  create(request: NoticeRequest): Observable<Notice> {
    return this.http.post<Notice>(NOTICES_URL, request);
  }

  /** `version` est celle de l'avis relu : l'API refuse la modification s'il a changé depuis. */
  update(id: string, version: number, request: NoticeRequest): Observable<Notice> {
    return this.http.put<Notice>(`${NOTICES_URL}/${id}`, { ...request, version });
  }

  transition(
    { id, version }: Pick<Notice, 'id' | 'version'>,
    action: NoticeAction,
    comment: string | null = null,
  ): Observable<Notice> {
    return this.http.post<Notice>(`${NOTICES_URL}/${id}/transitions`, { action, version, comment });
  }

  /** Deux avis comparés et jugés différents : la paire n'est plus proposée. */
  markDistinct(firstId: string, secondId: string): Observable<void> {
    return this.http.post<void>(`${DUPLICATES_URL}/distinct`, { firstId, secondId });
  }

  saveTranslation(noticeId: string, request: TranslationRequest): Observable<Translation> {
    return this.http.put<Translation>(translationUrl(noticeId), request);
  }
}

/** Nombre d'avis par statut, affiché dans l'en-tête et dans la liste. */
@Service()
export class NoticeCounts {
  private readonly session = inject(Session);
  private readonly resource = httpResource<Record<NoticeStatus, number>>(() =>
    this.session.canManageNotices() ? `${NOTICES_URL}/counts` : undefined,
  );

  /** Absent tant qu'il est inconnu. */
  readonly byStatus = computed(() => (this.resource.hasValue() ? this.resource.value() : null));
  readonly total = computed(() => {
    const counts = this.byStatus();
    return counts && Object.values(counts).reduce((sum, count) => sum + count, 0);
  });

  refresh(): void {
    this.resource.reload();
  }
}
