import { Component, effect, inject } from '@angular/core';
import { NavigationEnd, Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { filter } from 'rxjs';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Flash } from '../core/flash';
import { Reports } from '../core/reports';
import { Session } from '../core/session';

@Component({
  selector: 'app-shell',
  imports: [RouterLink, RouterLinkActive, RouterOutlet],
  templateUrl: './shell.html',
  styleUrl: './shell.css',
})
export class Shell {
  protected readonly session = inject(Session);
  protected readonly flash = inject(Flash);
  private readonly reports = inject(Reports);
  protected readonly pendingReports = this.reports.pendingCount;
  private readonly router = inject(Router);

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
      });
  }

  /** Quitte d'abord la page, pour qu'une saisie non enregistrée puisse encore être conservée. */
  protected async logout(): Promise<void> {
    if (await this.router.navigate(['/connexion'])) {
      this.session.logout();
    }
  }
}
