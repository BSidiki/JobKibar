import { Component } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Icon } from '../shared/icon';

/** Raccourcis vers les référentiels et les doublons. */
@Component({
  selector: 'app-reference-links',
  imports: [Icon, RouterLink],
  template: `
    @for (link of links; track link.path) {
      <a [routerLink]="link.path" [class]="'tone-' + link.tone">
        <span class="top"
          ><app-icon class="icon" [name]="link.icon" /><app-icon name="arrow-right"
        /></span>
        <strong>{{ link.label }}</strong>
        <span>{{ link.text }}</span>
      </a>
    }
  `,
  styles: `
    :host {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(13rem, 1fr));
      gap: 0.9rem;
      margin-top: 1.25rem;
    }
    a {
      padding: 0.8rem 1rem;
      color: var(--ink);
      font-size: 0.875rem;
      text-decoration: none;
      background: var(--tone-card);
      border: 1px solid var(--tone-bg);
      border-radius: 12px;
    }
    a:hover {
      border-color: var(--tone);
    }
    .top {
      display: flex;
      align-items: center;
      justify-content: space-between;
      margin-bottom: 0.4rem;
      color: var(--tone-icon, var(--tone));
      font-size: 1.3rem;
    }
    .icon {
      padding: 0.35rem;
      font-size: 1.8rem;
      background: var(--tone-bg);
      border-radius: 10px;
    }
    strong {
      display: block;
      font-size: 0.9375rem;
    }
  `,
})
export class ReferenceLinks {
  protected readonly links = [
    {
      path: '/organismes',
      icon: 'building-community',
      tone: 'green',
      label: 'Gérer les organismes',
      text: 'Ministères, entreprises, ONG, institutions',
    },
    {
      path: '/categories',
      icon: 'stack-2',
      tone: 'gold',
      label: 'Gérer les catégories',
      text: 'Métiers proposés aux candidats',
    },
    {
      path: '/secteurs',
      icon: 'briefcase',
      tone: 'blue',
      label: 'Voir les secteurs',
      text: 'Administration, entreprises, ONG…',
    },
    {
      path: '/doublons',
      icon: 'copy',
      tone: 'violet',
      label: 'Détecter les doublons',
      text: 'Comparer et fusionner les avis',
    },
  ] as const;
}
