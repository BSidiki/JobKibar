import { Component, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { Candidates } from '../core/candidates';
import { Candidate } from '../core/models';
import { Modal } from '../shared/modal';

/** Suspension d'un candidat, avec un motif gardé dans le journal. */
@Component({
  selector: 'app-suspend-dialog',
  imports: [Modal],
  template: `
    <app-modal
      [heading]="'Suspendre ' + (candidate().fullName ?? candidate().email) + ' ?'"
      (closed)="closed.emit()"
    >
      <p>
        Son accès sera coupé immédiatement. Rien n'est effacé, et son abonnement éventuel continue
        de courir. Vous pourrez réactiver le compte.
      </p>
      <form (submit)="$event.preventDefault(); submit(reason.value)">
        <div class="field">
          <label for="suspend-reason">Motif</label>
          <textarea
            #reason
            id="suspend-reason"
            rows="3"
            maxlength="500"
            aria-describedby="suspend-hint"
          ></textarea>
          <p class="hint" id="suspend-hint">
            Gardé dans le journal d'audit, même si le compte est supprimé : n'y écrivez ni nom ni
            coordonnées.
          </p>
        </div>
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button danger" [disabled]="pending()">Suspendre</button>
          <button type="button" class="button quiet" (click)="closed.emit()">Annuler</button>
        </div>
      </form>
    </app-modal>
  `,
})
export class SuspendDialog {
  readonly candidate = input.required<Candidate>();
  readonly suspended = output<Candidate>();
  readonly closed = output<void>();

  private readonly candidates = inject(Candidates);
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  protected async submit(reason: string): Promise<void> {
    if (!reason.trim()) {
      this.error.set('Indiquez le motif de la suspension.');
      return;
    }
    if (this.pending()) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    try {
      this.suspended.emit(
        await firstValueFrom(this.candidates.suspend(this.candidate().id, reason.trim())),
      );
    } catch (error) {
      this.error.set(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }
}
