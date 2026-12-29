import { Component, computed, inject, input, linkedSignal, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { DuplicatePair, Notice, NoticeAction, NoticeStatus } from '../core/models';
import { Notices } from '../core/notices';
import { StatusBadge } from '../notices/status-badge';
import { Modal } from '../shared/modal';

/** Du plus utile à garder au moins avancé. */
const ADVANCEMENT: NoticeStatus[] = ['PUBLIE', 'SUSPENDU', 'VALIDE', 'A_VERIFIER', 'BROUILLON'];

/** Choix de l'avis gardé. L'autre est écarté avec les actions ordinaires, et garde son historique. */
@Component({
  selector: 'app-merge-dialog',
  imports: [Modal, StatusBadge],
  template: `
    <app-modal heading="Quel avis garder ?" (closed)="closed.emit()">
      <form (submit)="$event.preventDefault(); merge()">
        <fieldset>
          <legend class="visually-hidden">Avis à garder</legend>
          @for (notice of [pair().first, pair().second]; track notice.id) {
            <label [class.chosen]="kept().id === notice.id">
              <input
                type="radio"
                name="kept"
                [value]="notice.id"
                [checked]="kept().id === notice.id"
                (change)="kept.set(notice)"
              />
              <span>
                <strong>{{ notice.title }}</strong>
                {{ notice.sourceName ?? 'Source non renseignée' }}
              </span>
              <app-status-badge [status]="notice.status" />
            </label>
          }
        </fieldset>
        @if (action()) {
          <p>
            {{ outcome() }} Ses informations ne sont pas recopiées : complétez l’avis gardé s’il le
            faut.
          </p>
        } @else {
          <p class="alert warning" role="alert">
            L’autre avis est déjà validé : repassez-le d’abord en brouillon depuis sa fiche, ou
            gardez-le.
          </p>
        }
        @if (error(); as message) {
          <p class="alert" role="alert">{{ message }}</p>
        }
        <div class="buttons">
          <button type="submit" class="button primary" [disabled]="pending() || !action()">
            Garder cet avis
          </button>
          <button type="button" class="button quiet" (click)="closed.emit()">Annuler</button>
        </div>
      </form>
    </app-modal>
  `,
  styles: `
    form,
    fieldset {
      display: grid;
      gap: 0.75rem;
    }
    fieldset {
      min-width: 0;
      margin: 0;
      padding: 0;
      border: 0;
    }
    label {
      display: flex;
      align-items: center;
      gap: 0.75rem;
      padding: 0.7rem 0.9rem;
      font-size: 0.875rem;
      border: 1px solid var(--line-strong);
      border-radius: var(--radius);
      cursor: pointer;
    }
    .chosen {
      background: var(--primary-soft);
      border-color: var(--primary);
    }
    input {
      flex: none;
      width: 1.1rem;
      min-height: 1.1rem;
      margin: 0;
    }
    label span {
      flex: 1;
      min-width: 0;
      overflow-wrap: anywhere;
    }
    strong {
      display: block;
      font-size: 0.9375rem;
    }
    p {
      margin: 0;
    }
  `,
})
export class MergeDialog {
  readonly pair = input.required<DuplicatePair>();
  readonly done = output<void>();
  readonly closed = output<void>();

  private readonly notices = inject(Notices);
  /** Proposé d'abord : l'avis le plus avancé, pour ne pas retirer une offre déjà en ligne. */
  protected readonly kept = linkedSignal<Notice>(() => {
    const { first, second } = this.pair();
    const rank = (notice: Notice) => ADVANCEMENT.indexOf(notice.status);
    return rank(second) < rank(first) ? second : first;
  });
  protected readonly discarded = computed(() => {
    const { first, second } = this.pair();
    return this.kept().id === first.id ? second : first;
  });
  /** Absente si l'avis à écarter ne peut l'être à son statut actuel. */
  protected readonly action = computed<NoticeAction | undefined>(() =>
    (['REJECT', 'ARCHIVE'] as const).find((action) =>
      this.discarded().allowedActions.includes(action),
    ),
  );
  protected readonly outcome = computed(() =>
    this.action() === 'REJECT'
      ? 'L’autre avis sera rejeté.'
      : this.discarded().status === 'PUBLIE'
        ? 'L’autre avis sera archivé définitivement et retiré du public.'
        : 'L’autre avis sera archivé définitivement.',
  );
  protected readonly pending = signal(false);
  protected readonly error = signal<string | null>(null);

  protected async merge(): Promise<void> {
    const action = this.action();
    if (!action || this.pending()) {
      return;
    }
    this.pending.set(true);
    this.error.set(null);
    try {
      const comment = `Doublon de « ${this.kept().title} »`;
      await firstValueFrom(this.notices.transition(this.discarded(), action, comment));
      this.done.emit();
    } catch (error) {
      this.error.set(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }
}
