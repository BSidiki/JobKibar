import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { CollectionReport } from '../core/collection';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { StatCard } from '../shared/stat-card';

/** En-tête, chiffres et onglets communs aux référentiels et aux doublons. */
@Component({
  selector: 'app-references-frame',
  imports: [Icon, PageHeader, RouterLink, RouterLinkActive, StatCard],
  template: `
    <app-page-header
      icon="database"
      heading="Gestion des sources officielles et des organismes"
      subtitle="Configurez les sources officielles, gérez les organismes, les catégories et les secteurs, et traitez les doublons."
    >
      <div class="buttons">
        <a class="button outline" routerLink="/avis/nouveau"
          ><app-icon name="cloud-upload" />Collecte manuelle</a
        >
        <ng-content select="[action]" />
      </div>
    </app-page-header>
    @let overview = report.overview();
    <div class="stats">
      <app-stat-card
        icon="broadcast"
        tone="green"
        label="Sources officielles"
        [value]="overview?.sources?.total"
        [indicator]="overview?.sources"
      />
      <app-stat-card
        icon="building-community"
        tone="blue"
        label="Organismes"
        [value]="overview?.organizations?.total"
        [indicator]="overview?.organizations"
      />
      <app-stat-card
        icon="stack-2"
        tone="gold"
        label="Catégories"
        [value]="overview?.categories?.total"
        [indicator]="overview?.categories"
      />
      <app-stat-card
        icon="briefcase"
        tone="violet"
        label="Secteurs d’activité"
        [value]="overview?.sectors"
      />
      <app-stat-card
        icon="copy"
        tone="red"
        label="Doublons à traiter"
        [value]="overview?.duplicates"
      />
    </div>
    <nav aria-label="Référentiels">
      @for (tab of tabs; track tab.path) {
        <a [routerLink]="tab.path" routerLinkActive="current" ariaCurrentWhenActive="page"
          ><app-icon [name]="tab.icon" />{{ tab.label }}</a
        >
      }
    </nav>
    <ng-content />
  `,
  styles: `
    .outline {
      color: var(--primary);
      border-color: var(--primary);
    }
    .stats {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr));
      gap: 0.9rem;
      margin-bottom: 1.1rem;
    }
    nav {
      display: flex;
      margin-bottom: 1.1rem;
      overflow-x: auto;
      border-bottom: 1px solid var(--line);
    }
    nav a {
      display: inline-flex;
      align-items: center;
      gap: 0.7rem;
      padding: 0.85rem 1.5rem;
      color: var(--ink);
      font: 500 0.9375rem/1.3 var(--menu-font);
      text-decoration: none;
      white-space: nowrap;
      border: 1px solid transparent;
      border-bottom: 3px solid transparent;
      border-radius: 10px 10px 0 0;
    }
    nav a:hover {
      background: #eef1f4;
    }
    nav a:focus-visible {
      outline-offset: -3px;
    }
    nav app-icon {
      font-size: 1.35rem;
    }
    nav .current {
      color: var(--accent);
      font-weight: 600;
      background: var(--surface);
      border-color: var(--line);
      border-bottom-color: var(--accent);
    }
  `,
})
export class ReferencesFrame {
  protected readonly report = inject(CollectionReport);
  protected readonly tabs = [
    { path: '/sources', icon: 'broadcast', label: 'Sources officielles' },
    { path: '/organismes', icon: 'building-community', label: 'Organismes' },
    { path: '/categories', icon: 'stack-2', label: 'Catégories' },
    { path: '/secteurs', icon: 'briefcase', label: 'Secteurs d’activité' },
    { path: '/doublons', icon: 'copy', label: 'Détection des doublons' },
  ] as const;

  constructor() {
    this.report.refresh();
  }
}
