import { DecimalPipe } from '@angular/common';
import { Component, computed } from '@angular/core';
import { RouterLink } from '@angular/router';
import { periodOf } from '../commercial/period';
import { commercialReport } from '../core/commercial';
import { PLACEMENTS, Placement } from '../core/models';
import { Icon } from '../shared/icon';
import { IconName } from '../shared/icon-paths';
import { PageHeader } from '../shared/page-header';
import { AdvertisingTabs } from './advertising-tabs';
import { PLACEMENT_LABELS, clickRate } from './labels';

const DETAILS: Record<Placement, { icon: IconName; tone: string; text: string }> = {
  LISTE: {
    icon: 'layout-list',
    tone: 'green',
    text: 'Entre les avis de la liste, dans l’application.',
  },
  FICHE: { icon: 'file-text', tone: 'red', text: 'Au bas de la fiche d’un avis.' },
};

/** Emplacements prévus dans l'application, avec leur occupation et leurs résultats sur 30 jours. */
@Component({
  selector: 'app-placement-page',
  imports: [AdvertisingTabs, DecimalPipe, Icon, PageHeader, RouterLink],
  template: `
    <app-page-header
      icon="ad-2"
      heading="Emplacements publicitaires"
      subtitle="Endroits de l’application où une campagne peut s’afficher."
    >
      <a class="button danger" routerLink="/campagnes/nouvelle"
        ><app-icon name="plus" />Nouvelle campagne</a
      >
    </app-page-header>
    <app-advertising-tabs />
    @if (report.error(); as failure) {
      <div class="alert" role="alert">
        {{ failure.message }}
        <button type="button" class="button quiet" (click)="report.reload()">Réessayer</button>
      </div>
    }
    <div class="list">
      <table>
        <thead>
          <tr>
            <th scope="col">Emplacement</th>
            <th scope="col">Image acceptée</th>
            <th scope="col">Campagnes en cours</th>
            <th scope="col">Affichages (30 jours)</th>
            <th scope="col">Clics (30 jours)</th>
            <th scope="col">Statut</th>
          </tr>
        </thead>
        <tbody>
          @for (item of placements(); track item.value) {
            <tr>
              <td class="title">
                <span [class]="'place tone-' + item.tone"
                  ><app-icon [name]="item.icon" /><span
                    ><strong>{{ item.label }}</strong
                    ><span class="muted">{{ item.text }}</span></span
                  ></span
                >
              </td>
              <td data-label="Image acceptée">
                600 à 2 400 px de large, 1,5 à 4 fois plus large que haute
              </td>
              <td data-label="Campagnes en cours">{{ item.running ?? '–' }}</td>
              <td data-label="Affichages (30 jours)">
                {{ item.views === undefined ? '–' : (item.views | number) }}
              </td>
              <td data-label="Clics (30 jours)">
                {{ item.clicks === undefined ? '–' : (item.clicks | number) }}
                @if (item.views) {
                  <span class="muted">({{ clickRate(item.views, item.clicks ?? 0) }})</span>
                }
              </td>
              <td data-label="Statut">
                @if (item.running !== undefined) {
                  <span [class]="'badge tone-' + (item.running ? 'green' : 'grey')">{{
                    item.running ? 'Occupé' : 'Libre'
                  }}</span>
                }
              </td>
            </tr>
          }
        </tbody>
      </table>
    </div>
    <p class="muted">
      Les abonnés Premium ne voient aucune publicité. Un nouvel emplacement demande une mise à jour
      de l’application.
    </p>
  `,
  styleUrl: '../shared/list.css',
  styles: `
    .title .place {
      display: flex;
      align-items: center;
      gap: 0.9rem;
    }
    .place app-icon {
      padding: 0.5rem;
      color: var(--tone);
      font-size: 2.3rem;
      background: var(--tone-bg);
      border-radius: 10px;
    }
  `,
})
export class PlacementPage {
  protected readonly clickRate = clickRate;
  protected readonly report = commercialReport(computed(() => periodOf('30-jours')));
  /** Sans campagne, un emplacement est absent de la réponse : il vaut zéro. */
  protected readonly placements = computed(() => {
    const report = this.report.value();
    return PLACEMENTS.map((value) => {
      const found = report?.placements.find((item) => item.placement === value);
      const absent = report ? 0 : undefined;
      const { running, views, clicks } = found ?? {
        running: absent,
        views: absent,
        clicks: absent,
      };
      return { running, views, clicks, value, label: PLACEMENT_LABELS[value], ...DETAILS[value] };
    });
  });
}
