import { Component, input } from '@angular/core';
import { Role } from '../core/models';
import { Icon } from '../shared/icon';
import { IconName } from '../shared/icon-paths';
import { ROLE_LABELS } from './labels';

const ICONS: Record<Role, IconName> = {
  SUPER_ADMIN: 'crown',
  ADMIN_RECRUITMENT: 'users-group',
  ADMIN_COMMERCIAL: 'chart-bar',
};

/** Rôle officiel, sous le nom que lui donne l'API. Le nom français l'accompagne pour la lecture d'écran. */
@Component({
  selector: 'app-role-badge',
  imports: [Icon],
  template: `
    <span [class]="role()" [title]="labels[role()]">
      <app-icon [name]="icons[role()]" />{{ role() }}
    </span>
  `,
  styles: `
    span {
      display: inline-flex;
      align-items: center;
      gap: 0.45rem;
      padding: 0.25rem 0.7rem;
      color: #fff;
      font: 600 0.75rem/1.4 var(--menu-font);
      white-space: nowrap;
      border-radius: 7px;
    }
    app-icon {
      font-size: 1.05rem;
    }
    .SUPER_ADMIN {
      background: var(--accent);
    }
    .ADMIN_RECRUITMENT {
      background: var(--primary);
    }
    .ADMIN_COMMERCIAL {
      background: #8a5a00;
    }
  `,
})
export class RoleBadge {
  readonly role = input.required<Role>();
  protected readonly icons = ICONS;
  protected readonly labels = ROLE_LABELS;
}
