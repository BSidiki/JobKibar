import { AbstractControl, FormGroup, ValidationErrors, ValidatorFn } from '@angular/forms';

/** Même règle que le backend : adresse absolue en http ou https. Un champ vide est admis. */
export const webUrl: ValidatorFn = (control): ValidationErrors | null => {
  const value = String(control.value ?? '').trim();
  if (!value) {
    return null;
  }
  const valid = /^https?:\/\/[^\s/]+\S*$/i.test(value) && URL.canParse(value);
  return valid ? null : { webUrl: true };
};

/** Refuse aussi un texte composé uniquement d'espaces, contrairement à Validators.required. */
export const notBlank: ValidatorFn = (control): ValidationErrors | null =>
  String(control.value ?? '').trim() ? null : { required: true };

const MIN_PASSWORD_LENGTH = 12;
const MAX_PASSWORD_BYTES = 72;

/** Même règle que le backend, qui ne prend en compte que les 72 premiers octets. */
export const newPassword: ValidatorFn = (control): ValidationErrors | null => {
  const value = String(control.value ?? '');
  const valid =
    !value ||
    (value.trim() &&
      value.length >= MIN_PASSWORD_LENGTH &&
      new TextEncoder().encode(value).length <= MAX_PASSWORD_BYTES);
  return valid ? null : { newPassword: true };
};

/** Saisie répétée d'un autre champ du même formulaire. */
export const sameAs =
  (name: string): ValidatorFn =>
  (control): ValidationErrors | null =>
    control.value === control.parent?.get(name)?.value ? null : { sameAs: true };

/** Texte saisi, ou null s'il est vide : une information absente ne devient pas un texte vide. */
export function textOrNull(value: string | null): string | null {
  return value?.trim() || null;
}

export function errorMessage({ errors }: AbstractControl): string | null {
  if (!errors) {
    return null;
  }
  if (errors['server']) {
    return String(errors['server']);
  }
  if (errors['required']) {
    return 'Ce champ est obligatoire.';
  }
  if (errors['email']) {
    return 'Saisissez une adresse e-mail valide.';
  }
  if (errors['webUrl']) {
    return 'Saisissez une adresse complète, commençant par http:// ou https://.';
  }
  if (errors['newPassword']) {
    return `Choisissez entre ${MIN_PASSWORD_LENGTH} et ${MAX_PASSWORD_BYTES} caractères ; une lettre accentuée compte double.`;
  }
  if (errors['sameAs']) {
    return 'Les deux saisies sont différentes.';
  }
  if (errors['maxlength']) {
    return `${errors['maxlength'].requiredLength} caractères au maximum.`;
  }
  return 'Valeur invalide.';
}

/**
 * Affiche sur chaque champ l'erreur renvoyée par l'API ; elle disparaît dès que le champ est modifié.
 * Renvoie les messages des champs absents du formulaire.
 */
export function applyServerErrors(form: FormGroup, fields: Record<string, string>): string[] {
  const unmatched: string[] = [];
  for (const [name, message] of Object.entries(fields)) {
    const control = form.get(name);
    if (control) {
      control.setErrors({ server: message });
      control.markAsTouched();
    } else {
      unmatched.push(message);
    }
  }
  return unmatched;
}

/** Place le curseur sur le premier champ en erreur, une fois celui-ci affiché. */
export function focusFirstError(host: HTMLElement): void {
  setTimeout(() => {
    host.querySelector<HTMLElement>('[aria-invalid="true"]')?.focus();
  });
}
