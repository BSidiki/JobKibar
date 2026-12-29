import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Organization } from '../core/models';
import { ORGANIZATIONS_URL } from '../core/references';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { Pagination } from '../shared/pagination';
import { ActiveBadge } from '../shared/active-badge';
import { Flag } from '../shared/flag';
import { Icon } from '../shared/icon';
import { SECTOR_LABELS } from './labels';
import { OrganizationDialog } from './organization-dialog';
import { ReferenceList } from './reference-list';
import { ReferencesFrame } from './references-frame';

@Component({
  selector: 'app-organization-list-page',
  imports: [
    Flag,
    ReferencesFrame,
    Icon,
    ActiveBadge,
    ConfirmDialog,
    OrganizationDialog,
    Pagination,
    RouterLink,
  ],
  templateUrl: './organization-list-page.html',
  styleUrls: ['../shared/list.css', './reference-list.css'],
})
export class OrganizationListPage extends ReferenceList<Organization> {
  protected override readonly url = ORGANIZATIONS_URL;
  protected readonly sectorLabels = SECTOR_LABELS;

  protected override sendActive(id: string, active: boolean) {
    return this.references.setOrganizationActive(id, active);
  }
}
