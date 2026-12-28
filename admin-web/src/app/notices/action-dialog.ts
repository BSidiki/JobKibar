import {
  Component,
  ElementRef,
  computed,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { Notice, NoticeAction } from '../core/models';
import { Notices } from '../core/notices';
import { Modal } from '../shared/modal';
import { ACTIONS } from './labels';

/** Confirmation d'un changement de statut, avec son motif s'il y a lieu. */
@Component({
  selector: 'app-action-dialog',
  imports: [Modal],
  template: `
    <app-modal [heading]="view().label + ' cet avis ?'" (closed)="closed.emit()">
      <form (submit)="$event.preventDefault(); submit()">
        <p>{{ view().confirm?.text }}</p>
        @if (view().confirm?.comment; as mode) {
          <div class="field">
            <label for="comment">Motif{{ mode === 'optional' ? ' (facultatif)' : '' }}</label>
            <textarea
              #commentField
              id="comment"
              rows="3"
              maxlength="1000"
              aria-describedby="comment-hint"
              [attr.aria-invalid]="missing() || null"
              (input)="missing.set(false)"
            ></textarea>
            <p class="hint" id="comment-hint">Conservé dans l'historique de l'avis.</p>
            @if (missing()) {
              <p class="field-error" role="alert">Indiquez un motif.</p>
            }
          </div>
        }
        @if (error(); as failure) {
          <p class="alert" role="alert">{{ failure.message }}</p>
        }
        <div class="buttons">
          <button
            type="submit"
            class="button"
            [class.primary]="view().style === 'primary'"
            [class.danger]="view().style === 'danger'"
            [disabled]="pending()"
          >
            {{ view().label }}
          </button>
          <button type="button" class="button quiet" (click)="closed.emit()">Annuler</button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    form {
      display: grid;
      gap: 1rem;
    }
    form > p {
      margin: 0;
    }
  `,
})
export class ActionDialog {
  readonly notice = input.required<Notice>();
  readonly action = input.required<NoticeAction>();
  readonly done = output<Notice>();
  readonly closed = output<void>();

  private readonly notices = inject(Notices);
  private readonly commentField = viewChild<ElementRef<HTMLTextAreaElement>>('commentField');
  protected readonly view = computed(() => ACTIONS[this.action()]);
  protected readonly pending = signal(false);
  protected readonly missing = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  protected async submit(): Promise<void> {
    if (this.pending()) {
      return;
    }
    const text = this.commentField()?.nativeElement.value.trim() ?? '';
    if (this.view().confirm?.comment === 'required' && !text) {
      this.missing.set(true);
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    try {
      this.done.emit(
        await firstValueFrom(this.notices.transition(this.notice(), this.action(), text || null)),
      );
    } catch (error) {
      this.error.set(toApiError(error));
    } finally {
      this.pending.set(false);
    }
  }
}
