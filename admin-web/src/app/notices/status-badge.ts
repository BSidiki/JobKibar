import { Component, computed, input } from '@angular/core';
import { NoticeStatus } from '../core/models';
import { STATUS_LABELS } from './labels';

const TONES: Record<NoticeStatus, string> = {
  BROUILLON: 'grey',
  A_VERIFIER: 'gold',
  VALIDE: 'blue',
  PUBLIE: 'green',
  SUSPENDU: 'red',
  EXPIRE: 'red',
  REJETE: 'red',
  ARCHIVE: 'grey',
};

@Component({
  selector: 'app-status-badge',
  template: '<span [class]="\'badge tone-\' + tone()">{{ label() }}</span>',
})
export class StatusBadge {
  readonly status = input.required<NoticeStatus>();
  protected readonly tone = computed(() => TONES[this.status()]);
  protected readonly label = computed(() => STATUS_LABELS[this.status()]);
}
