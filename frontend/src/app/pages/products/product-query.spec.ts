import { convertToParamMap } from '@angular/router';
import { filtersFrom, NO_FILTERS, pageFrom, toSearch } from './product-query';

describe('product query', () => {
  it('ignores values that make no sense', () => {
    const params = convertToParamMap({
      category: 'CARS',
      minPrice: 'cheap',
      maxPrice: '-5',
      sort: 'toString',
      page: '-1',
    });

    expect(filtersFrom(params)).toEqual(NO_FILTERS);
    expect(pageFrom(params)).toBe(0);
  });

  it('never has a lowest price above the highest', () => {
    const { minPrice, maxPrice } = filtersFrom(
      convertToParamMap({ minPrice: '500', maxPrice: '100' }),
    );

    expect([minPrice, maxPrice]).toEqual([100, 100]);
  });

  it('has no price limit when the slider is at its end', () => {
    expect(toSearch({ ...NO_FILTERS, minPrice: 10 })).toEqual({ minPrice: 10 });
  });
});
