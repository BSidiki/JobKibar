import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Account, AccountRequest, TemporaryPassword } from './models';

export const ACCOUNTS_URL = '/api/v1/admin/users';

/** Comptes administrateurs. */
@Service()
export class Accounts {
  private readonly http = inject(HttpClient);

  create(request: AccountRequest): Observable<TemporaryPassword> {
    return this.http.post<TemporaryPassword>(ACCOUNTS_URL, request);
  }

  update(id: string, request: AccountRequest): Observable<Account> {
    return this.http.put<Account>(`${ACCOUNTS_URL}/${id}`, request);
  }

  setActive(id: string, active: boolean): Observable<Account> {
    const action = active ? 'reactivate' : 'deactivate';
    return this.http.post<Account>(`${ACCOUNTS_URL}/${id}/${action}`, null);
  }

  resetPassword(id: string): Observable<TemporaryPassword> {
    return this.http.post<TemporaryPassword>(`${ACCOUNTS_URL}/${id}/reset-password`, null);
  }
}
