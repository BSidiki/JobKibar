import { HttpClient } from '@angular/common/http';
import { Service, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { DepositAccount, DepositAccountRequest } from './models';

export const DEPOSITS_URL = '/api/v1/admin/premium/deposits';
export const DEPOSIT_ACCOUNTS_URL = '/api/v1/admin/premium/deposit-accounts';

/** Dépôts directs des candidats, et numéros où ils les font. */
@Service()
export class Deposits {
  private readonly http = inject(HttpClient);

  validate(id: string): Observable<void> {
    return this.http.post<void>(`${DEPOSITS_URL}/${id}/validation`, null);
  }

  refuse(id: string, reason: string): Observable<void> {
    return this.http.post<void>(`${DEPOSITS_URL}/${id}/refusal`, { reason });
  }

  proof(id: string): Observable<Blob> {
    return this.http.get(`${DEPOSITS_URL}/${id}/proof`, { responseType: 'blob' });
  }

  /** Ajoute le numéro, ou le modifie si `id` est donné. */
  saveAccount(request: DepositAccountRequest, id?: string): Observable<DepositAccount> {
    return id
      ? this.http.put<DepositAccount>(`${DEPOSIT_ACCOUNTS_URL}/${id}`, request)
      : this.http.post<DepositAccount>(DEPOSIT_ACCOUNTS_URL, request);
  }
}
