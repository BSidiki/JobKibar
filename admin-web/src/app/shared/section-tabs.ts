import { Component, input } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';
import { Icon } from './icon';
import { IconName } from './icon-paths';

export interface SectionTab {
  path: string;
  icon: IconName;
  label: string;
}

/** Passage entre les pages d'une même rubrique : onglets soulignés de rouge. */
@Component({
  selector: 'app-section-tabs',
  imports: [Icon, RouterLink, RouterLinkActive],
  template: `
    <nav [attr.aria-label]="label()">
      @for (tab of tabs(); track tab.path) {
        <a
          [routerLink]="tab.path"
          routerLinkActive="current"
          [routerLinkActiveOptions]="{
            paths: 'exact',
            queryParams: 'ignored',
            fragment: 'ignored',
            matrixParams: 'ignored',
          }"
          ariaCurrentWhenActive="page"
          ><app-icon [name]="tab.icon" />{{ tab.label }}</a
        >
      }
    </nav>
  `,
  styles: `
    nav {
      display: flex;
      margin-bottom: 1.1rem;
      overflow-x: auto;
      border-bottom: 1px solid var(--line);
    }
    nav a {
      display: inline-flex;
      align-items: center;
      gap: 0.55rem;
      padding: 0.85rem 1rem;
      color: var(--ink);
      font: 500 0.9375rem/1.3 var(--menu-font);
      text-decoration: none;
      white-space: nowrap;
      border: 1px solid transparent;
      border-bottom: 3px solid transparent;
      border-radius: 10px 10px 0 0;
    }
    nav a:hover {
      background: #eef1f4;
    }
    nav a:focus-visible {
      outline-offset: -3px;
    }
    nav app-icon {
      font-size: 1.35rem;
    }
    nav .current {
      color: var(--accent);
      font-weight: 600;
      background: var(--surface);
      border-color: var(--line);
      border-bottom-color: var(--accent);
    }
  `,
})
export class SectionTabs {
  readonly label = input.required<string>();
  readonly tabs = input.required<SectionTab[]>();
}
