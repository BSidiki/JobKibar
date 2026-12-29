import { Directive, Signal, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { Flash } from '../core/flash';
import { Notice, NoticeAction } from '../core/models';
import { NoticeCounts, Notices } from '../core/notices';
import { ACTIONS } from './labels';

/** Changements de statut communs aux pages de relecture d'un avis. */
@Directive()
export abstract class NoticeActions {
  protected abstract readonly notice: Signal<Notice | null>;

  private readonly notices = inject(Notices);
  private readonly flash = inject(Flash);
  private readonly counts = inject(NoticeCounts);
  protected readonly actionViews = ACTIONS;
  protected readonly confirming = signal<NoticeAction | null>(null);
  protected readonly pending = signal(false);
  protected readonly actionError = signal<ApiError | null>(null);

  protected async start(action: NoticeAction): Promise<void> {
    const notice = this.notice();
    if (!notice || this.pending()) {
      return;
    }
    this.actionError.set(null);
    if (ACTIONS[action].confirm) {
      this.confirming.set(action);
      return;
    }
    this.pending.set(true);
    try {
      this.applied(action, await firstValueFrom(this.notices.transition(notice, action)));
    } catch (error) {
      this.actionError.set(toApiError(error));
    } finally {
      this.pending.set(false);
    }
  }

  /** À compléter par la page, qui remplace l'avis affiché. */
  protected applied(action: NoticeAction, _updated: Notice): void {
    this.confirming.set(null);
    this.flash.success(ACTIONS[action].done);
    this.counts.refresh();
  }
}
