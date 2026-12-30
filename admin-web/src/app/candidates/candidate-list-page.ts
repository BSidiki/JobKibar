import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import { Component, computed, inject, input, linkedSignal, signal } from '@angular/core';
import { Router, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { toApiError } from '../core/api-error';
import { CANDIDATES_URL, Candidates } from '../core/candidates';
import { Flash } from '../core/flash';
import { CANDIDATE_STATES, Candidate, CandidateCounts, Page } from '../core/models';
import { Flag } from '../shared/flag';
import { Icon } from '../shared/icon';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { Modal } from '../shared/modal';
import { PageHeader } from '../shared/page-header';
import { Pagination } from '../shared/pagination';
import { StatCard } from '../shared/stat-card';
import { CANDIDATE_VIEWS } from './labels';
import { SuspendDialog } from './suspend-dialog';

const COUNTRIES = { BF: 'Burkina Faso', ML: 'Mali', NE: 'Niger' };

/** Candidats inscrits. Les filtres vivent dans l'adresse. */
@Component({
  selector: 'app-candidate-list-page',
  imports: [
    DatePipe,
    Flag,
    Icon,
    Modal,
    PageHeader,
    Pagination,
    RouterLink,
    StatCard,
    SuspendDialog,
  ],
  templateUrl: './candidate-list-page.html',
  styleUrls: ['../shared/list.css', '../commercial/search.css', '../shared/list-tools.css'],
})
export class CandidateListPage {
  readonly q = input<string>();
  readonly etat = input<string>();
  readonly pays = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();

  private readonly router = inject(Router);
  private readonly candidates = inject(Candidates);
  private readonly flash = inject(Flash);

  protected readonly states = CANDIDATE_STATES;
  protected readonly views = CANDIDATE_VIEWS;
  protected readonly countries = Object.entries(COUNTRIES);
  protected readonly countryNames: Record<string, string> = COUNTRIES;
  protected readonly filtered = computed(() => !!(this.q() || this.etat() || this.pays()));
  protected readonly items = httpResource<Page<Candidate>>(() => ({
    url: CANDIDATES_URL,
    params: withoutEmpty({
      q: this.q(),
      state: this.etat(),
      country: this.pays(),
      page: pageIndex(this.page()),
    }),
  }));
  /** Garde la page précédente à l'écran pendant le chargement de la suivante. */
  protected readonly shown = linkedSignal<Page<Candidate> | undefined, Page<Candidate> | undefined>(
    {
      source: () => (this.items.hasValue() ? this.items.value() : undefined),
      computation: (loaded, previous) => loaded ?? previous?.value,
    },
  );
  protected readonly loadError = computed(() => {
    const error = this.items.error();
    return error ? toApiError(error) : null;
  });
  private readonly countResource = httpResource<CandidateCounts>(() => `${CANDIDATES_URL}/counts`);
  protected readonly counts = computed(() =>
    this.countResource.hasValue() ? this.countResource.value() : undefined,
  );
  protected readonly viewing = signal<Candidate | null>(null);
  protected readonly suspending = signal<Candidate | null>(null);
  protected readonly pending = signal(false);

  /** Tout changement de filtre ramène à la première page. */
  protected filter(name: 'q' | 'etat' | 'pays', value: string): void {
    void this.router.navigate([], {
      queryParams: { [name]: value.trim() || null, page: null },
      queryParamsHandling: 'merge',
    });
  }

  protected onSuspended(): void {
    this.suspending.set(null);
    this.changed('Compte suspendu. Son accès est coupé.');
  }

  /** Sans confirmation : une réactivation ne retire rien et s'annule aussitôt. */
  protected async reactivate(item: Candidate): Promise<void> {
    if (this.pending()) {
      return;
    }
    this.pending.set(true);
    try {
      await firstValueFrom(this.candidates.reactivate(item.id));
      this.changed('Compte réactivé.');
    } catch (error) {
      this.flash.error(toApiError(error).message);
    } finally {
      this.pending.set(false);
    }
  }

  private changed(message: string): void {
    this.flash.success(message);
    this.items.reload();
    this.countResource.reload();
  }
}
