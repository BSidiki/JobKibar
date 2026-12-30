import { Component, computed, input } from '@angular/core';
import { PaymentMethod } from '../core/models';
import { METHOD_LABELS } from './labels';

/** Moyen de paiement. Un nom sur une couleur, en attendant les logos officiels des opérateurs. */
@Component({
  selector: 'app-method-badge',
  template: '@if (method()) {<span [class]="method()!">{{ label() }}</span>} @else {–}',
  styles: `
    span {
      display: inline-block;
      padding: 0.1rem 0.6rem;
      font-size: 0.8125rem;
      font-weight: 600;
      white-space: nowrap;
      border-radius: 7px;
    }
    .ORANGE_MONEY {
      color: #1a1a1a;
      background: #ff8a1f;
    }
    .MOOV_MONEY {
      color: #fff;
      background: #0b57c2;
    }
    .CORIS_MONEY {
      color: #fff;
      background: #143a73;
    }
    .WAVE {
      color: #1a1a1a;
      background: #1dc8ff;
    }
  `,
})
export class MethodBadge {
  readonly method = input.required<PaymentMethod | null>();
  protected readonly label = computed(() => {
    const method = this.method();
    return method && METHOD_LABELS[method];
  });
}
