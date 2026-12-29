import { Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';
import { Icon } from './icon';
import { IconName } from './icon-paths';

/** Titre d'une page, avec son pictogramme ou un retour, et ses actions à droite. */
@Component({
  selector: 'app-page-header',
  imports: [Icon, RouterLink],
  template: `
    @if (back(); as target) {
      <a class="back" [routerLink]="target" [attr.aria-label]="backLabel()" [title]="backLabel()">
        <app-icon name="arrow-left" />
      </a>
    }
    @if (icon(); as name) {
      <span class="tile"><app-icon [name]="name" /></span>
    }
    <div class="text">
      <h1>{{ heading() }}</h1>
      @if (subtitle(); as text) {
        <p>{{ text }}</p>
      }
    </div>
    <div class="buttons"><ng-content /></div>
  `,
  styles: `
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0.75rem 1rem;
      margin-bottom: 1.25rem;
    }
    .tile {
      display: inline-flex;
      padding: 0.7rem;
      color: #fff;
      font-size: 1.6rem;
      background: linear-gradient(135deg, #0a7a33, var(--primary));
      border-radius: 10px;
    }
    .back {
      display: inline-flex;
      padding: 0.35rem;
      color: var(--ink);
      font-size: 1.2rem;
      border-radius: var(--radius);
    }
    .back:hover {
      background: #eef1f4;
    }
    .text {
      flex: 1 1 16rem;
      min-width: 0;
    }
    h1,
    p {
      margin: 0;
    }
    .buttons:empty {
      display: none;
    }
  `,
})
export class PageHeader {
  readonly heading = input.required<string>();
  readonly subtitle = input<string>();
  readonly icon = input<IconName>();
  /** Adresse de la page précédente. */
  readonly back = input<string | string[]>();
  readonly backLabel = input('Retour');
}
