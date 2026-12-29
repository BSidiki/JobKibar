import { DatePipe } from '@angular/common';
import { Component, computed } from '@angular/core';
import { RouterLink } from '@angular/router';
import { DuplicateSummary } from '../collection/duplicate-summary';
import { ReferenceLinks } from '../collection/reference-links';
import { SourceStates } from '../collection/source-states';
import { Source } from '../core/models';
import { SOURCES_URL } from '../core/references';
import { ActiveBadge } from '../shared/active-badge';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { Flag } from '../shared/flag';
import { Icon } from '../shared/icon';
import { IconName } from '../shared/icon-paths';
import { Pagination } from '../shared/pagination';
import { ReferenceList } from './reference-list';
import { ReferencesFrame } from './references-frame';
import { SourceDialog } from './source-dialog';

@Component({
  selector: 'app-source-list-page',
  imports: [
    ActiveBadge,
    ConfirmDialog,
    DatePipe,
    DuplicateSummary,
    Flag,
    Icon,
    Pagination,
    ReferenceLinks,
    ReferencesFrame,
    RouterLink,
    SourceDialog,
    SourceStates,
  ],
  templateUrl: './source-list-page.html',
  styleUrls: ['../shared/list.css', './reference-list.css'],
})
export class SourceListPage extends ReferenceList<Source> {
  protected override readonly url = SOURCES_URL;
  protected readonly siteOf = siteOf;
  /** Date du dernier dépôt, par source. */
  protected readonly lastCollected = computed(
    () =>
      new Map(
        this.report.usage()?.sources.map((usage) => [usage.sourceId, usage.lastCollectedAt]) ?? [],
      ),
  );

  protected override sendActive(id: string, active: boolean) {
    return this.references.setSourceActive(id, active);
  }
}

/** Nature du site, d'après son adresse. */
export function siteOf(url: string): { host: string; type: string; icon: IconName } {
  let host = url;
  try {
    host = new URL(url).hostname;
  } catch {
    // Adresse illisible : montrée telle quelle.
  }
  const network = (['facebook', 'linkedin'] as const).find((name) =>
    new RegExp(`(^|\\.)${name}\\.com$`).test(host),
  );
  return network
    ? { host, type: 'Réseau social', icon: `brand-${network}` }
    : { host, type: 'Site web', icon: 'world' };
}
