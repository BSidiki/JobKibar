import { HttpClient, HttpParams } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DocumentKind, Notice, NoticeDocument } from './models';
import { NOTICES_URL } from './notices';

/** Même limite que le backend et le reverse proxy. */
export const MAX_DOCUMENT_SIZE = 10 * 1024 * 1024;
export const MAX_DOCUMENTS = 5;

export const documentsUrl = (noticeId: string) => `${NOTICES_URL}/${noticeId}/documents`;

type NoticeVersion = Pick<Notice, 'id' | 'version'>;

/** PDF joints à un avis. Chaque ajout ou retrait crée une nouvelle version de l'avis : le recharger ensuite. */
@Service()
export class Documents {
  private readonly http = inject(HttpClient);

  add({ id, version }: NoticeVersion, file: File, kind: DocumentKind): Observable<NoticeDocument> {
    const form = new FormData();
    form.set('kind', kind);
    form.set('version', String(version));
    form.set('file', file);
    return this.http.post<NoticeDocument>(documentsUrl(id), form);
  }

  remove({ id, version }: NoticeVersion, documentId: string): Observable<void> {
    const params = new HttpParams().set('version', version);
    return this.http.delete<void>(`${documentsUrl(id)}/${documentId}`, { params });
  }

  /** Un simple lien ne suffirait pas : l'API exige le jeton dans un en-tête. */
  content(noticeId: string, documentId: string): Observable<Blob> {
    return this.http.get(`${documentsUrl(noticeId)}/${documentId}`, { responseType: 'blob' });
  }
}
