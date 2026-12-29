import {
  Component,
  ElementRef,
  computed,
  effect,
  inject,
  linkedSignal,
  signal,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  ActivatedRouteSnapshot,
  NavigationEnd,
  Router,
  RouterLink,
  RouterOutlet,
} from '@angular/router';
import { filter } from 'rxjs';
import packageInfo from '../../../package.json';
import { Flash } from '../core/flash';
import { NoticeCounts } from '../core/notices';
import { Reports } from '../core/reports';
import { Session } from '../core/session';
import { Icon } from '../shared/icon';
import { Logo } from '../shared/logo';
import { findInMenu, menuFor } from './menu';

type Popup = 'notifications' | 'help' | 'account';

/** Cadre de l'administration : menu latéral, en-tête, fil d'Ariane et messages. */
@Component({
  selector: 'app-shell',
  imports: [Icon, Logo, RouterLink, RouterOutlet],
  templateUrl: './shell.html',
  styleUrl: './shell.css',
  host: {
    '(document:click)': 'closeOutside($event)',
    '(document:keydown.escape)': 'escape()',
  },
})
export class Shell {
  protected readonly session = inject(Session);
  protected readonly flash = inject(Flash);
  private readonly reports = inject(Reports);
  private readonly counts = inject(NoticeCounts);
  private readonly router = inject(Router);
  private readonly host = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;

  protected readonly version = packageInfo.version;
  private readonly url = signal(this.router.url);
  private readonly pageTitle = signal('');
  protected readonly menu = computed(() => menuFor(this.session));
  protected readonly position = computed(() => findInMenu(this.menu(), this.url()));
  /** Le groupe de la page affichée est déplié ; un autre peut l'être à la main. */
  protected readonly opened = linkedSignal(() => this.position()?.group.label ?? null);
  /** Sur grand écran, le bouton replie le menu ; sur petit écran, il l'ouvre par-dessus la page. */
  protected readonly toggled = signal(false);
  protected readonly popup = signal<Popup | null>(null);

  protected readonly breadcrumb = computed(() => {
    const position = this.position();
    const title = this.pageTitle();
    // Sur la page même de l'entrée du menu, son nom suffit : le titre ne ferait que le répéter.
    const path = this.url().split('?')[0];
    const onLink = position?.link?.path === path || position?.group.path === path;
    const labels = [position?.group.label, position?.link?.label, onLink ? null : title];
    return labels.filter(
      (label, index): label is string => !!label && labels.indexOf(label) === index,
    );
  });
  protected readonly todo = computed(() => {
    const review = this.counts.byStatus()?.A_VERIFIER ?? 0;
    const reports = this.reports.pendingCount();
    return [
      {
        count: review,
        text: review > 1 ? 'avis attendent leur validation' : 'avis attend sa validation',
        path: '/avis',
        params: { status: 'A_VERIFIER' },
      },
      {
        count: reports,
        text: reports > 1 ? 'signalements à traiter' : 'signalement à traiter',
        path: '/signalements',
        params: {},
      },
    ].filter((item) => item.count > 0);
  });
  protected readonly todoCount = computed(() =>
    this.todo().reduce((sum, item) => sum + item.count, 0),
  );

  constructor() {
    // Session expirée, ou fermée depuis un autre onglet.
    effect(() => {
      if (!this.session.user()) {
        void this.router.navigate(['/connexion'], { queryParams: { retour: this.router.url } });
      }
    });
    // Un message survit au changement de page qui suit l'action, pas au suivant.
    let shown = this.flash.message();
    this.router.events
      .pipe(
        filter((event) => event instanceof NavigationEnd),
        takeUntilDestroyed(),
      )
      .subscribe(() => {
        if (shown && shown === this.flash.message()) {
          this.flash.clear();
        }
        shown = this.flash.message();
        this.reports.refreshCount();
        this.counts.refresh();
        this.popup.set(null);
        if (this.isSmallScreen()) {
          this.toggled.set(false);
        }
        this.locate();
      });
    this.locate();
  }

  private locate(): void {
    this.url.set(this.router.url);
    let route: ActivatedRouteSnapshot = this.router.routerState.snapshot.root;
    while (route.firstChild) {
      route = route.firstChild;
    }
    this.pageTitle.set(route.title ?? '');
  }

  protected toggleGroup(label: string): void {
    this.opened.update((current) => (current === label ? null : label));
  }

  protected togglePopup(popup: Popup): void {
    this.popup.update((current) => (current === popup ? null : popup));
  }

  protected closeOutside(event: Event): void {
    if (this.popup() && !(event.target as Element).closest?.('.popup-host')) {
      this.popup.set(null);
    }
  }

  protected escape(): void {
    if (this.popup()) {
      this.host.querySelector<HTMLElement>('.popup-host > [aria-expanded="true"]')?.focus();
      this.popup.set(null);
    } else if (this.isSmallScreen()) {
      this.toggled.set(false);
    }
  }

  protected search(field: HTMLInputElement): void {
    const q = field.value.trim();
    if (q) {
      field.value = '';
      void this.router.navigate(['/avis'], { queryParams: { q } });
    }
  }

  /** Quitte d'abord la page, pour qu'une saisie non enregistrée puisse encore être conservée. */
  protected async logout(): Promise<void> {
    if (await this.router.navigate(['/connexion'])) {
      this.session.logout();
    }
  }

  private isSmallScreen(): boolean {
    return window.matchMedia?.('(max-width: 64rem)').matches ?? false;
  }
}
