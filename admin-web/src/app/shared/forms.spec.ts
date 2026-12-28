import { HttpErrorResponse } from '@angular/common/http';
import { FormControl, FormGroup } from '@angular/forms';
import { toApiError } from '../core/api-error';
import { applyServerErrors, newPassword, notBlank, textOrNull, webUrl } from './forms';

describe('Règles de saisie', () => {
  it.each(['', '  ', 'https://exemple.test/avis?id=1', 'HTTP://exemple.test'])(
    'accepte le lien « %s »',
    (value) => expect(webUrl(new FormControl(value))).toBeNull(),
  );

  it.each(['exemple.test', 'javascript:alert(1)', 'https://', 'https://a b.test', 'ftp://a.test'])(
    'refuse le lien « %s »',
    (value) => expect(webUrl(new FormControl(value))).not.toBeNull(),
  );

  it('ne prend pas des espaces pour une valeur', () => {
    expect(notBlank(new FormControl('   '))).toEqual({ required: true });
    expect(textOrNull('   ')).toBeNull();
    expect(textOrNull(' Niamey ')).toBe('Niamey');
  });

  it('mesure un mot de passe en caractères, puis en octets', () => {
    const accepted = (value: string) => newPassword(new FormControl(value)) === null;
    expect(accepted('a'.repeat(11))).toBe(false);
    expect(accepted('a'.repeat(12))).toBe(true);
    expect(accepted('é'.repeat(36))).toBe(true);
    expect(accepted('é'.repeat(37))).toBe(false);
    expect(accepted(' '.repeat(12))).toBe(false);
  });

  it("rattache les erreurs de l'API à leur champ et rend les autres", () => {
    const form = new FormGroup({ title: new FormControl('x') });
    expect(applyServerErrors(form, { title: 'trop long', version: 'absente' })).toEqual([
      'absente',
    ]);
    expect(form.controls.title.errors).toEqual({ server: 'trop long' });
  });
});

describe("Erreurs de l'API", () => {
  it('reprend le message et les champs du backend', () => {
    const error = new HttpErrorResponse({
      status: 400,
      error: {
        code: 'VALIDATION_FAILED',
        detail: 'Les données envoyées sont invalides.',
        errors: [{ field: 'title', code: 'NotBlank', message: 'ne doit pas être vide' }],
      },
    });
    expect(toApiError(error)).toEqual({
      code: 'VALIDATION_FAILED',
      message: 'Les données envoyées sont invalides.',
      fields: { title: 'ne doit pas être vide' },
    });
  });

  it('distingue un serveur injoignable d’une réponse inattendue', () => {
    expect(toApiError(new HttpErrorResponse({ status: 0 })).code).toBe('NETWORK');
    expect(toApiError(new HttpErrorResponse({ status: 500, error: '<html>' })).code).toBe(
      'UNKNOWN',
    );
  });
});
