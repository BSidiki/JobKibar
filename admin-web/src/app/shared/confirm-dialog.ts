import { Component, input, output } from '@angular/core';
import { Modal } from './modal';

/** Demande de confirmation. Le parent exécute l'action et ferme la fenêtre. */
@Component({
  selector: 'app-confirm-dialog',
  imports: [Modal],
  template: `
    <app-modal [heading]="heading()" (closed)="closed.emit()">
      <ng-content />
      @if (error(); as message) {
        <p class="alert" role="alert">{{ message }}</p>
      }
      <div class="buttons">
        <button
          type="button"
          class="button danger"
          [disabled]="pending()"
          (click)="confirmed.emit()"
        >
          {{ action() }}
        </button>
        <button type="button" class="button quiet" (click)="closed.emit()">Annuler</button>
      </div>
    </app-modal>
  `,
  styles: `
    .buttons {
      margin-top: 1.25rem;
    }
  `,
})
export class ConfirmDialog {
  readonly heading = input.required<string>();
  /** Libellé du bouton de confirmation. */
  readonly action = input.required<string>();
  readonly pending = input(false);
  readonly error = input<string | null>(null);
  readonly confirmed = output<void>();
  readonly closed = output<void>();
}
