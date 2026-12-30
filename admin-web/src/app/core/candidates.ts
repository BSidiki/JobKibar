import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Candidate } from './models';

export const CANDIDATES_URL = '/api/v1/admin/candidates';

/** Comptes candidats. Ils se consultent et se suspendent ; seul le candidat modifie ou supprime le sien. */
@Service()
export class Candidates {
  private readonly http = inject(HttpClient);

  suspend(id: string, reason: string): Observable<Candidate> {
    return this.http.post<Candidate>(`${CANDIDATES_URL}/${id}/suspend`, { reason });
  }

  reactivate(id: string): Observable<Candidate> {
    return this.http.post<Candidate>(`${CANDIDATES_URL}/${id}/reactivate`, null);
  }
}
