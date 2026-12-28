import { Component, computed, input } from '@angular/core';
import { NoticeStatus } from '../core/models';
import { STATUS_LABELS } from './labels';

@Component({
  selector: 'app-status-badge',
  template: '<span [class]="status()">{{ label() }}</span>',
  styles: `
    span {
      display: inline-block;
      padding: 0.1rem 0.6rem;
      border-radius: 99px;
      font-size: 0.8125rem;
      font-weight: 600;
      white-space: nowrap;
      color: #45524c;
      background: #e8ecea;
    }
    .A_VERIFIER {
      color: #7a4300;
      background: #fdebcb;
    }
    .VALIDE {
      color: #1b4a80;
      background: #dfebf9;
    }
    .PUBLIE {
      color: #fff;
      background: var(--primary);
    }
    .SUSPENDU,
    .REJETE {
      color: #96271b;
      background: #fbe3df;
    }
  `,
})
export class StatusBadge {
  readonly status = input.required<NoticeStatus>();
  protected readonly label = computed(() => STATUS_LABELS[this.status()]);
}
