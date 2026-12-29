import { ChartPoint } from './area-chart';

/** `2026-07` donne « Juil. » et « juillet 2026 ». */
export function monthNames(month: string): Pick<ChartPoint, 'label' | 'name'> {
  const date = new Date(`${month}-01T00:00:00Z`);
  const format = (options: Intl.DateTimeFormatOptions) =>
    new Intl.DateTimeFormat('fr', { timeZone: 'UTC', ...options }).format(date);
  const label = format({ month: 'short' });
  return {
    label: label[0].toUpperCase() + label.slice(1),
    name: format({ month: 'long', year: 'numeric' }),
  };
}
