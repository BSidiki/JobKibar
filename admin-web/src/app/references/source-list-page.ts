import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Source } from '../core/models';
import { SOURCES_URL } from '../core/references';
import { ConfirmDialog } from '../shared/confirm-dialog';
import { Pagination } from '../shared/pagination';
import { ActiveBadge } from '../shared/active-badge';
import { Icon } from '../shared/icon';
import { PageHeader } from '../shared/page-header';
import { SourceDialog } from './source-dialog';
import { ReferenceList } from './reference-list';

@Component({
  selector: 'app-source-list-page',
  imports: [Icon, PageHeader, ActiveBadge, ConfirmDialog, SourceDialog, Pagination, RouterLink],
  templateUrl: './source-list-page.html',
  styleUrls: ['../shared/list.css', './reference-list.css'],
})
export class SourceListPage extends ReferenceList<Source> {
  protected override readonly url = SOURCES_URL;

  protected override sendActive(id: string, active: boolean) {
    return this.references.setSourceActive(id, active);
  }
}
