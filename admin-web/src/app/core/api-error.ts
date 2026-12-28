import { HttpErrorResponse } from '@angular/common/http';

/** Erreur de l'API sous une forme affichable. */
export interface ApiError {
  /** Code stable de l'API, ou NETWORK / UNKNOWN si la réponse ne vient pas d'elle. */
  code: string;
  message: string;
  /** Messages par nom de champ. */
  fields: Record<string, string>;
}

const UNREACHABLE = [0, 502, 503, 504];

export function toApiError(error: unknown): ApiError {
  if (error instanceof HttpErrorResponse) {
    const body: unknown = error.error;
    if (isProblem(body)) {
      const fields = Object.fromEntries((body.errors ?? []).map((e) => [e.field, e.message]));
      return { code: body.code, message: body.detail, fields };
    }
    if (UNREACHABLE.includes(error.status)) {
      return {
        code: 'NETWORK',
        message: 'Le serveur est injoignable. Vérifiez votre connexion, puis réessayez.',
        fields: {},
      };
    }
  }
  return {
    code: 'UNKNOWN',
    message: 'Une erreur inattendue est survenue. Veuillez réessayer.',
    fields: {},
  };
}

interface Problem {
  code: string;
  detail: string;
  errors?: { field: string; message: string }[];
}

function isProblem(body: unknown): body is Problem {
  return typeof body === 'object' && body !== null && 'code' in body && 'detail' in body;
}
