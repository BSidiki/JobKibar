import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { ACCOUNTS_URL } from '../core/accounts';
import { toApiError } from '../core/api-error';
import { AUDIT_SUBJECTS, Account, AuditEntry, Page } from '../core/models';
import { STATUS_LABELS } from '../notices/labels';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { Pagination } from '../shared/pagination';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { SUBJECT_LABELS, auditLabel, auditLink } from './labels';

/** Journal des actions, de la plus récente à la plus ancienne. Les filtres vivent dans l'adresse. */
@Component({
  selector: 'app-audit-log-page',
  imports: [Icon, PageHeader, DatePipe, Pagination, RouterLink],
  templateUrl: './audit-log-page.html',
  styleUrls: [
    '../shared/list.css',
    '../shared/notice.css',
    '../commercial/search.css',
    '../shared/list-tools.css',
    './audit-log-page.css',
  ],
})
export class AuditLogPage {
  readonly q = input<string>();
  readonly type = input<string>();
  readonly auteur = input<string>();
  readonly du = input<string>();
  readonly au = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  private readonly router = inject(Router);
  protected readonly subjects = AUDIT_SUBJECTS;
  protected readonly subjectLabels = SUBJECT_LABELS;
  protected readonly statusLabels = STATUS_LABELS;
  protected readonly label = auditLabel;
  protected readonly link = auditLink;
  protected readonly filtered = computed(
    () => !!(this.q() || this.type() || this.auteur() || this.du() || this.au()),
  );

  protected readonly accounts = httpResource<Page<Account>>(() => ({
    url: ACCOUNTS_URL,
    params: { sort: 'fullName', size: 100 },
  }));
  /** Rôles actuels de chaque auteur : le journal ne garde pas ceux du moment de l'action. */
  protected readonly rolesOf = computed(
    () =>
      new Map(
        this.accounts.hasValue()
          ? this.accounts.value().content.map(({ id, roles }) => [id, roles.join(', ')])
          : [],
      ),
  );
  protected readonly entries = httpResource<Page<AuditEntry>>(() => ({
    url: '/api/v1/admin/audit-log',
    params: withoutEmpty({
      q: this.q(),
      type: this.type(),
      actorId: this.auteur(),
      from: this.du(),
      to: this.au(),
      page: pageIndex(this.page()),
    }),
  }));
  /** Garde la page précédente à l'écran pendant le chargement de la suivante. */
  protected readonly shown = linkedSignal<
    Page<AuditEntry> | undefined,
    Page<AuditEntry> | undefined
  >({
    source: () => (this.entries.hasValue() ? this.entries.value() : undefined),
    computation: (loaded, previous) => loaded ?? previous?.value,
  });
  protected readonly error = computed(() => {
    const error = this.entries.error();
    return error ? toApiError(error) : null;
  });

  /** Tout changement de filtre ramène à la première page. */
  protected filter(name: 'q' | 'type' | 'auteur' | 'du' | 'au', value: string): void {
    void this.router.navigate(['/journal'], {
      queryParams: { [name]: value.trim() || null, page: null },
      queryParamsHandling: 'merge',
    });
  }
}
