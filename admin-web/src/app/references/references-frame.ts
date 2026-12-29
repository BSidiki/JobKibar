import { Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';
import { CollectionReport } from '../core/collection';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { SectionTab, SectionTabs } from '../shared/section-tabs';
import { StatCard } from '../shared/stat-card';

/** En-tête, chiffres et onglets communs aux référentiels et aux doublons. */
@Component({
  selector: 'app-references-frame',
  imports: [Icon, PageHeader, RouterLink, SectionTabs, StatCard],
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
    <app-section-tabs label="Référentiels" [tabs]="tabs" />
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
  `,
})
export class ReferencesFrame {
  protected readonly report = inject(CollectionReport);
  protected readonly tabs: SectionTab[] = [
    { path: '/sources', icon: 'broadcast', label: 'Sources officielles' },
    { path: '/organismes', icon: 'building-community', label: 'Organismes' },
    { path: '/categories', icon: 'stack-2', label: 'Catégories' },
    { path: '/secteurs', icon: 'briefcase', label: 'Secteurs d’activité' },
    { path: '/doublons', icon: 'copy', label: 'Détection des doublons' },
  ];

  constructor() {
    this.report.refresh();
  }
}
