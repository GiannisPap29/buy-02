import { ParamMap, Params } from '@angular/router';
import { CATEGORY_LABELS, ProductCategory, ProductSearch } from '../../core/models/product';

// Right end of the price slider. There it means "no upper limit", so dearer products are found too.
export const PRICE_LIMIT = 1000;

export const SORT_LABELS = {
  newest: 'Newest',
  priceAsc: 'Price: low to high',
  priceDesc: 'Price: high to low',
} as const;

export interface ProductFilters {
  q: string;
  category: ProductCategory | '';
  minPrice: number;
  maxPrice: number;
  sort: keyof typeof SORT_LABELS;
}

export const NO_FILTERS: ProductFilters = {
  q: '',
  category: '',
  minPrice: 0,
  maxPrice: PRICE_LIMIT,
  sort: 'newest',
};

// The page URL holds the filters (/products?q=lamp&category=HOME), so a search can be reloaded, shared and reached with
// the back button. Values that make no sense, e.g. typed by hand, are ignored.
export function filtersFrom(params: ParamMap): ProductFilters {
  const category = params.get('category') ?? '';
  const sort = params.get('sort') ?? '';
  const minPrice = price(params.get('minPrice'), 0);
  const maxPrice = price(params.get('maxPrice'), PRICE_LIMIT);
  return {
    q: (params.get('q') ?? '').slice(0, 100),
    category: Object.hasOwn(CATEGORY_LABELS, category) ? (category as ProductCategory) : '',
    minPrice: Math.min(minPrice, maxPrice),
    maxPrice,
    sort: Object.hasOwn(SORT_LABELS, sort) ? (sort as ProductFilters['sort']) : 'newest',
  };
}

// Pages are counted from 1 in the URL and from 0 in the API
export function pageFrom(params: ParamMap): number {
  const page = Number(params.get('page'));
  return Number.isInteger(page) && page > 1 ? page - 1 : 0;
}

// Only the filters that are set; the rest stays out of the URL and of the API call
export function toSearch(filters: ProductFilters): ProductSearch {
  return {
    q: filters.q.trim() || undefined,
    category: filters.category || undefined,
    minPrice: filters.minPrice > 0 ? filters.minPrice : undefined,
    maxPrice: filters.maxPrice < PRICE_LIMIT ? filters.maxPrice : undefined,
    sort: filters.sort === 'newest' ? undefined : filters.sort,
  };
}

export function toQueryParams(filters: ProductFilters): Params {
  return { ...toSearch(filters) };
}

function price(value: string | null, fallback: number): number {
  const number = Number(value);
  return value && number >= 0 && number <= PRICE_LIMIT ? number : fallback;
}
