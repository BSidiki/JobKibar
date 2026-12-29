import { niceTicks } from './charts/area-chart';
import { pageNumbers } from './pagination';

describe('Pagination et graduations', () => {
  it('garde les pages voisines, la première et la dernière', () => {
    expect(pageNumbers(1, 3)).toEqual([1, 2, 3]);
    expect(pageNumbers(1, 10)).toEqual([1, 2, 0, 10]);
    expect(pageNumbers(5, 10)).toEqual([1, 0, 4, 5, 6, 0, 10]);
  });

  it('choisit des graduations entières et rondes', () => {
    expect(niceTicks(0)).toEqual([0, 1]);
    expect(niceTicks(3)).toEqual([0, 1, 2, 3]);
    expect(niceTicks(1248)).toEqual([0, 250, 500, 750, 1000, 1250]);
    expect(niceTicks(11).at(-1)).toBeGreaterThanOrEqual(11);
  });
});
