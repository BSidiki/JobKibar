import { DatePipe } from '@angular/common';
import { httpResource } from '@angular/common/http';
import {
  Component,
  ElementRef,
  computed,
  inject,
  input,
  linkedSignal,
  viewChild,
} from '@angular/core';
import { Router, RouterLink, Scroll } from '@angular/router';
import { first } from 'rxjs';
import { toApiError } from '../core/api-error';
import { CollectionReport } from '../core/collection';
import { Notice, Page } from '../core/models';
import { NOTICES_URL } from '../core/notices';
import { Icon } from '../shared/icon';
import { pageIndex, withoutEmpty } from '../shared/list-params';
import { PageHeader } from '../shared/page-header';
import { Pagination } from '../shared/pagination';
import { StatCard } from '../shared/stat-card';
import { CollectedNotice } from './collected-notice';
import { STAGES, stageBadge } from './stages';

/** Avis déposés par la collecte : la liste à gauche, l'avis choisi à droite. Le choix vit dans l'adresse. */
@Component({
  selector: 'app-collected-notices-page',
  imports: [CollectedNotice, DatePipe, Icon, PageHeader, Pagination, RouterLink, StatCard],
  templateUrl: './collected-notices-page.html',
  styleUrls: ['../shared/tabs.css', './collected-notices-page.css'],
})
export class CollectedNoticesPage {
  readonly q = input<string>();
  readonly etape = input<string>();
  /** À partir de 1 dans l'adresse, de 0 dans l'API. */
  readonly page = input<string>();
  /** Avis affiché ; à défaut, le premier de la liste. */
  readonly avis = input<string>();

  protected readonly report = inject(CollectionReport);
  private readonly router = inject(Router);
  private readonly detail = viewChild<unknown, ElementRef<HTMLElement>>(CollectedNotice, {
    read: ElementRef,
  });
  protected readonly stageBadge = stageBadge;

  protected readonly tabs = computed(() => {
    const collected = this.report.overview()?.collected;
    return [
      { value: undefined, label: 'Tous', count: collected?.detected },
      ...STAGES.map(({ value, label, count }) => ({
        value,
        label,
        count: collected && count(collected),
      })),
    ];
  });

  protected readonly notices = httpResource<Page<Notice>>(() => {
    const stage = STAGES.find(({ value }) => value === this.etape());
    return {
      url: NOTICES_URL,
      params: withoutEmpty({
        collected: true,
        q: this.q(),
        status: stage?.status,
        complete: stage?.complete,
        sort: 'createdAt,desc',
        size: 6,
        page: pageIndex(this.page()),
      }),
    };
  });
  /** Garde la page précédente à l'écran pendant le chargement de la suivante. */
  protected readonly shown = linkedSignal<Page<Notice> | undefined, Page<Notice> | undefined>({
    source: () => (this.notices.hasValue() ? this.notices.value() : undefined),
    computation: (loaded, previous) => loaded ?? previous?.value,
  });
  protected readonly error = computed(() => {
    const error = this.notices.error();
    return error ? toApiError(error) : null;
  });
  protected readonly selected = computed(() => this.avis() ?? this.shown()?.content[0]?.id);

  constructor() {
    this.report.refresh();
  }

  /** Sur un écran étroit, l'avis choisi est sous la liste : la page descend jusqu'à lui. */
  protected reveal(): void {
    if (matchMedia('(max-width: 80rem)').matches) {
      // Après le routeur, qui remonte en haut de la page pour le même événement.
      this.router.events
        .pipe(first((event) => event instanceof Scroll))
        .subscribe(() => setTimeout(() => this.detail()?.nativeElement.scrollIntoView()));
    }
  }

  protected search(q: string): void {
    void this.router.navigate([], {
      queryParams: { q: q.trim() || null, page: null, avis: null },
      queryParamsHandling: 'merge',
    });
  }

  /** L'avis affiché a changé : la liste et les chiffres aussi. Il reste affiché, même s'il quitte la liste. */
  protected changed(id: string): void {
    this.notices.reload();
    this.report.refresh();
    if (!this.avis()) {
      void this.router.navigate([], {
        queryParams: { avis: id },
        queryParamsHandling: 'merge',
        replaceUrl: true,
      });
    }
  }
}
