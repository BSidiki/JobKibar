import { Component, inject } from '@angular/core';
import { CollectionReport } from '../core/collection';
import { OrganizationSector } from '../core/models';
import { Icon } from '../shared/icon';
import { SECTOR_LABELS } from './labels';
import { ReferencesFrame } from './references-frame';

/** Secteurs d'activité des organismes. La liste est fixe : l'application mobile en dépend. */
@Component({
  selector: 'app-sector-list-page',
  imports: [Icon, ReferencesFrame],
  template: `
    <app-references-frame>
      <section class="card panel" aria-labelledby="list-title">
        <div class="panel-head">
          <h2 id="list-title"><app-icon name="briefcase" />Secteurs d’activité</h2>
        </div>
        <p class="muted">
          Cette liste est fixe, car les candidats s’en servent pour filtrer les offres. Le secteur
          se choisit sur la fiche de chaque organisme.
        </p>
        @if (report.usage(); as usage) {
          <div class="list">
            <table>
              <thead>
                <tr>
                  <th scope="col">Secteur</th>
                  <th scope="col">Organismes actifs</th>
                  <th scope="col">Offres en ligne</th>
                </tr>
              </thead>
              <tbody>
                @for (item of usage.sectors; track item.sector) {
                  <tr>
                    <td class="title">
                      <span class="name">{{ labels[item.sector] }}</span>
                    </td>
                    <td data-label="Organismes actifs">{{ item.organizations }}</td>
                    <td data-label="Offres en ligne">{{ item.published }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        } @else if (report.failed()) {
          <div class="alert" role="alert">
            Les secteurs n'ont pas pu être chargés.
            <button type="button" class="button quiet" (click)="report.refresh()">Réessayer</button>
          </div>
        } @else {
          <p class="muted" role="status">Chargement…</p>
        }
      </section>
    </app-references-frame>
  `,
  styleUrls: ['../shared/list.css', './reference-list.css'],
})
export class SectorListPage {
  protected readonly report = inject(CollectionReport);
  protected readonly labels: Record<OrganizationSector, string> = SECTOR_LABELS;
}
