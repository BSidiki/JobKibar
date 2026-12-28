import { Component, booleanAttribute, computed, input } from '@angular/core';

@Component({
  selector: 'app-active-badge',
  template: `<span [class.active]="active()">{{ label() }}</span>`,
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
    .active {
      color: var(--primary);
      background: var(--primary-soft);
    }
  `,
})
export class ActiveBadge {
  readonly active = input.required<boolean>();
  readonly feminine = input(false, { transform: booleanAttribute });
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
