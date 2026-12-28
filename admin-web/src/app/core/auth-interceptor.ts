import { HttpErrorResponse, HttpInterceptorFn, HttpRequest } from '@angular/common/http';
import { inject } from '@angular/core';
import { catchError, from, switchMap, throwError } from 'rxjs';
import { Session } from './session';

const PROTECTED = ['/api/v1/admin/', '/api/v1/account/'];

/**
 * Joint le jeton d'accès aux seules routes qui l'exigent. S'il a expiré, le renouvelle et rejoue la
 * requête une fois : un 401 est rendu avant tout traitement, la rejouer est donc sans risque.
 */
export const authInterceptor: HttpInterceptorFn = (request, next) => {
  if (!PROTECTED.some((prefix) => request.url.startsWith(prefix))) {
    return next(request);
  }
  const session = inject(Session);
  const token = session.accessToken();
  if (!token) {
    return next(request);
  }
  return next(withToken(request, token)).pipe(
    catchError((error: unknown) => {
      if (!(error instanceof HttpErrorResponse) || error.status !== 401) {
        return throwError(() => error);
      }
      return from(session.refresh(token)).pipe(
        switchMap((renewed) =>
          renewed ? next(withToken(request, renewed)) : throwError(() => error),
        ),
      );
    }),
  );
};

function withToken(request: HttpRequest<unknown>, token: string): HttpRequest<unknown> {
  return request.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
}
