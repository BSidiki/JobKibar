import { Component, computed, input } from '@angular/core';
import { ICONS, IconName } from './icon-paths';

/** Pictogramme décoratif, à la taille et à la couleur du texte qui l'entoure. */
@Component({
  selector: 'app-icon',
  template: `<svg viewBox="0 0 24 24" aria-hidden="true"><path [attr.d]="path()" /></svg>`,
  styles: `
    :host {
      display: inline-flex;
      flex: none;
      font-size: 1.25em;
    }
    svg {
      width: 1em;
      height: 1em;
      fill: none;
      stroke: currentcolor;
      stroke-width: 2;
      stroke-linecap: round;
      stroke-linejoin: round;
    }
  `,
})
export class Icon {
  readonly name = input.required<IconName>();
  protected readonly path = computed(() => ICONS[this.name()]);
}
