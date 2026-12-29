import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Notice, NoticeAction, NoticeRequest, Translation, TranslationRequest } from './models';

export const NOTICES_URL = '/api/v1/admin/notices';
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

  saveTranslation(noticeId: string, request: TranslationRequest): Observable<Translation> {
    return this.http.put<Translation>(translationUrl(noticeId), request);
  }
}
