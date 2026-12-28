import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';
import { ApiError, toApiError } from '../core/api-error';
import { Flash } from '../core/flash';
import { Page, Report, ReportHandling } from '../core/models';
import { REPORTS_URL, Reports } from '../core/reports';
import { REASON_LABELS, REPORT_STATUS_LABELS } from './labels';

/** Signalements d'un avis et leur traitement. Rien n'est affiché si l'avis n'en a aucun. */
@Component({
  selector: 'app-notice-reports',
  imports: [DatePipe],
  templateUrl: './notice-reports.html',
  styleUrl: './notice-reports.css',
})
export class NoticeReports {
  readonly noticeId = input.required<string>();

  private readonly service = inject(Reports);
  private readonly flash = inject(Flash);
  protected readonly reasonLabels = REASON_LABELS;
  protected readonly statusLabels = REPORT_STATUS_LABELS;

  protected readonly resource = httpResource<Page<Report>>(() => ({
    url: REPORTS_URL,
    params: { noticeId: this.noticeId(), size: 100 },
  }));
  private readonly reports = computed(() =>
    this.resource.hasValue() ? this.resource.value().content : [],
  );
  protected readonly pending = computed(() =>
    this.reports().filter((report) => report.status === 'A_TRAITER'),
  );
  protected readonly handled = computed(() =>
    this.reports().filter((report) => report.status !== 'A_TRAITER'),
  );
  /** Tous choisis au départ : le plus souvent, une même correction répond à tous. */
  protected readonly selected = linkedSignal<ReadonlySet<string>>(
    () => new Set(this.pending().map((report) => report.id)),
  );
  protected readonly sending = signal(false);
  protected readonly error = signal<ApiError | null>(null);

  protected toggle(id: string): void {
    const selected = new Set(this.selected());
    if (!selected.delete(id)) {
      selected.add(id);
    }
    this.selected.set(selected);
  }

  protected async handle(outcome: ReportHandling['outcome'], comment: string): Promise<void> {
    const ids = [...this.selected()];
    if (!ids.length || this.sending()) {
      return;
    }
    this.sending.set(true);
    this.error.set(null);
    try {
      await firstValueFrom(this.service.handle({ ids, outcome, comment: comment.trim() || null }));
      this.flash.success(ids.length > 1 ? 'Signalements traités.' : 'Signalement traité.');
      this.resource.reload();
    } catch (error) {
      this.error.set(toApiError(error));
    } finally {
      this.sending.set(false);
    }
  }

  protected reload(): void {
    this.error.set(null);
    this.resource.reload();
  }
}
