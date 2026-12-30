import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { Flash } from '../core/flash';
import {
  Page,
  REPORT_REASONS,
  REPORT_STATUSES,
  Report,
  ReportHandling,
  ReportStatus,
} from '../core/models';
import { REPORTS_URL, Reports } from '../core/reports';
import { StatusBadge } from '../notices/status-badge';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { Pagination } from '../shared/pagination';
import { Icon } from '../shared/icon';
import { Modal } from '../shared/modal';
import { PageHeader } from '../shared/page-header';
import { REASON_LABELS, REPORT_STATUS_LABELS, REPORT_TONES } from './labels';

/** Signalements des visiteurs, d'abord ceux à traiter. Ils se traitent sur la page de l'avis. */
@Component({
  selector: 'app-report-list-page',
  imports: [DatePipe, Icon, Modal, PageHeader, Pagination, RouterLink, StatusBadge],
  templateUrl: './report-list-page.html',
  styleUrls: [
    '../shared/list.css',
    '../shared/tabs.css',
    '../commercial/search.css',
    '../shared/list-tools.css',
    './report-list-page.css',
  ],
})
export class ReportListPage {
  /** Absent : à traiter ; « tous » : sans filtre. */
  readonly status = input<string>();
  readonly q = input<string>();
  readonly motif = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  private readonly router = inject(Router);
  private readonly service = inject(Reports);
  private readonly flash = inject(Flash);
  protected readonly reasonLabels = REASON_LABELS;
  protected readonly statusLabels = REPORT_STATUS_LABELS;
  protected readonly reasons = REPORT_REASONS;
  protected readonly tones = REPORT_TONES;
  private readonly counts = httpResource<Record<ReportStatus, number>>(
    () => `${REPORTS_URL}/counts`,
  );
  protected readonly tabs = computed(() => {
    const counts = this.counts.hasValue() ? this.counts.value() : undefined;
    return [
      {
        value: 'tous',
        label: 'Tous',
        tone: '',
        count: counts && Object.values(counts).reduce((sum, count) => sum + count, 0),
      },
      ...REPORT_STATUSES.map((value) => ({
        value: value === 'A_TRAITER' ? undefined : value,
        label: { A_TRAITER: 'En attente', CORRIGE: 'Traités', SANS_SUITE: 'Rejetés' }[value],
        tone: `tone-${REPORT_TONES[value]}`,
        count: counts?.[value],
      })),
    ];
  });

  protected readonly reports = httpResource<Page<Report>>(() => {
    const status = this.status() ?? 'A_TRAITER';
    return {
      url: REPORTS_URL,
      params: withoutEmpty({
        status: status === 'tous' ? undefined : status,
        q: this.q(),
        reason: this.motif(),
        page: pageIndex(this.page()),
      }),
    };
  });
  /** Garde la page précédente à l'écran pendant le chargement de la suivante. */
  protected readonly shown = linkedSignal<Page<Report> | undefined, Page<Report> | undefined>({
    source: () => (this.reports.hasValue() ? this.reports.value() : undefined),
    computation: (loaded, previous) => loaded ?? previous?.value,
  });
  protected readonly error = computed(() => {
    const error = this.reports.error();
    return error ? toApiError(error) : null;
  });

  protected readonly handling = signal<{
    report: Report;
    outcome: ReportHandling['outcome'];
  } | null>(null);
  protected readonly pending = signal(false);
  protected readonly handlingError = signal<string | null>(null);

  protected filter(name: 'q' | 'motif', value: string): void {
    void this.router.navigate(['/signalements'], {
      queryParams: { [name]: value.trim() || null, page: null },
      queryParamsHandling: 'merge',
    });
  }

  protected open(report: Report, outcome: ReportHandling['outcome']): void {
    this.handlingError.set(null);
    this.handling.set({ report, outcome });
  }

  protected async handle(comment: string): Promise<void> {
    const task = this.handling();
    if (!task || this.pending()) {
      return;
    }
    this.pending.set(true);
    this.handlingError.set(null);
    try {
      await firstValueFrom(
        this.service.handle({
          ids: [task.report.id],
          outcome: task.outcome,
          comment: comment.trim() || null,
        }),
      );
      this.handling.set(null);
      this.flash.success(
        task.outcome === 'CORRIGE' ? 'Signalement traité.' : 'Signalement rejeté.',
      );
      this.reports.reload();
      this.counts.reload();
    } catch (error) {
      this.handlingError.set(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }
}
