import { Component, computed, input } from '@angular/core';
import { CampaignState } from '../core/models';
import { STATE_LABELS } from './labels';

const TONES: Record<CampaignState, string> = {
  EN_COURS: 'green',
  PROGRAMMEE: 'blue',
  BROUILLON: 'grey',
  SUSPENDUE: 'gold',
  TERMINEE: 'grey',
};

@Component({
  selector: 'app-campaign-badge',
  template: '<span [class]="\'badge tone-\' + tone()">{{ label() }}</span>',
})
export class CampaignBadge {
  readonly state = input.required<CampaignState>();
  protected readonly tone = computed(() => TONES[this.state()]);
  protected readonly label = computed(() => STATE_LABELS[this.state()]);
}
