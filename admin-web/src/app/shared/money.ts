import { Pipe, PipeTransform } from '@angular/core';

const numbers = new Intl.NumberFormat('fr', { maximumFractionDigits: 0 });

/** « 1 200 F CFA ». */
export const money = (amount: number) => `${numbers.format(amount)}\u00a0F\u00a0CFA`;

@Pipe({ name: 'money' })
export class MoneyPipe implements PipeTransform {
  transform(amount: number | null | undefined): string {
    return amount === null || amount === undefined ? '–' : money(amount);
  }
}
