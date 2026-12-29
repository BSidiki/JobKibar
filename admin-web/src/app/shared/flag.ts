import { Component, input } from '@angular/core';

/** Drapeau d'un pays de l'AES. Décoratif : le nom ou le code du pays l'accompagne toujours. */
@Component({
  selector: 'app-flag',
  template: `
    <svg viewBox="0 0 30 20" aria-hidden="true">
      @switch (code()) {
        @case ('BF') {
          <path fill="#ef1c24" d="M0 0H30V10H0Z" />
          <path fill="#0b9a45" d="M0 10H30V20H0Z" />
          <path
            fill="#fcd20f"
            d="M15 5.8 16 8.7 19 8.7 16.6 10.5 17.5 13.4 15 11.6 12.5 13.4 13.4 10.5 11 8.7 14 8.700Z"
          />
        }
        @case ('ML') {
          <path fill="#0b9a45" d="M0 0H10V20H0Z" />
          <path fill="#fcd20f" d="M10 0H20V20H10Z" />
          <path fill="#ef1c24" d="M20 0H30V20H20Z" />
        }
        @case ('NE') {
          <path fill="#fff" d="M0 0H30V20H0Z" />
          <path fill="#f7701d" d="M0 0H30V6.700H0Z" />
          <path fill="#0b9a45" d="M0 13.300H30V20H0Z" />
          <circle fill="#f7701d" cx="15" cy="10" r="2.5" />
        }
        @default {
          <path fill="#dfe3e8" d="M0 0H30V20H0Z" />
        }
      }
    </svg>
  `,
  styles: `
    :host {
      display: inline-flex;
      flex: none;
      vertical-align: -0.1em;
    }
    svg {
      width: 1.45em;
      border-radius: 2px;
      box-shadow: 0 0 0 1px rgb(18 22 28 / 10%);
    }
  `,
})
export class Flag {
  readonly code = input.required<string | null>();
}
