import { Component, booleanAttribute, computed, input } from '@angular/core';

@Component({
  selector: 'app-active-badge',
  template: '<span [class]="\'badge tone-\' + tone()">{{ label() }}</span>',
})
export class ActiveBadge {
  readonly active = input.required<boolean>();
  readonly feminine = input(false, { transform: booleanAttribute });
  protected readonly tone = computed(() => (this.active() ? 'green' : 'grey'));
  protected readonly label = computed(() =>
    this.feminine()
      ? this.active()
        ? 'Active'
        : 'Désactivée'
      : this.active()
        ? 'Actif'
        : 'Désactivé',
  );
}
