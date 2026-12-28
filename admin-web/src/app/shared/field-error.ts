import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { AbstractControl } from '@angular/forms';
import { errorMessage } from './forms';

/** Message d'erreur d'un champ. Eager : l'état d'un contrôle réactif n'est pas un signal. */
@Component({
  selector: 'app-field-error',
  changeDetection: ChangeDetectionStrategy.Eager,
  template: `
    @if (control().touched && message(); as text) {
      <p class="field-error">{{ text }}</p>
    }
  `,
})
export class FieldError {
  readonly control = input.required<AbstractControl>();

  protected message(): string | null {
    return errorMessage(this.control());
  }
}
