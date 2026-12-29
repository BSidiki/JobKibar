import { Component, computed, input } from '@angular/core';
import { CampaignState } from '../core/models';
import { STATE_LABELS } from './labels';

@Component({
  selector: 'app-campaign-badge',
  template: `<span [class]="state()">{{ label() }}</span>`,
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
    .EN_COURS {
      color: var(--primary);
      background: var(--primary-soft);
    }
    .PROGRAMMEE {
      color: #1f4a7a;
      background: #e3edf8;
    }
    .SUSPENDUE {
      color: #7a4300;
      background: #fdebcb;
    }
  `,
})
export class CampaignBadge {
  readonly state = input.required<CampaignState>();
  protected readonly label = computed(() => STATE_LABELS[this.state()]);
}
