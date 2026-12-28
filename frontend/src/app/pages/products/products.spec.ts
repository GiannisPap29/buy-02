import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter, Router } from '@angular/router';
import { RouterTestingHarness } from '@angular/router/testing';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { Product, ProductPage } from '../../core/models/product';
import { CartService } from '../../core/services/cart';
import { ProductService } from '../../core/services/product';
import { Products } from './products';

@Component({ template: '' })
class Empty {}

const lamp: Product = {
  id: 'p1',
  name: 'Lamp',
  description: 'LED',
  price: 20,
  quantity: 2,
  category: 'HOME',
  userId: 's1',
  imageUrls: ['/api/media/images/m1'],
};
const chair: Product = { ...lamp, id: 'p2', name: 'Chair', quantity: 0, imageUrls: [] };

function page(items: Product[], total = items.length): ProductPage {
  return { items, page: 0, size: 12, total };
}

describe('Products', () => {
  const search = vi.fn();
  let harness: RouterTestingHarness;

  async function open(url: string): Promise<HTMLElement> {
    harness = await RouterTestingHarness.create(url);
    await harness.fixture.whenStable();
    return harness.routeNativeElement!;
  }

  // Changes a field, then waits for the 300 ms typing pause and the new results
  async function change(element: HTMLElement, selector: string, value: string): Promise<void> {
    const field = element.querySelector<HTMLInputElement | HTMLSelectElement>(selector)!;
    field.value = value;
    field.dispatchEvent(new Event(field instanceof HTMLSelectElement ? 'change' : 'input'));
    await new Promise((resolve) => setTimeout(resolve, 350));
    await harness.fixture.whenStable();
  }

  beforeEach(() => {
    search.mockReset().mockReturnValue(of(page([lamp, chair])));
    TestBed.configureTestingModule({
      providers: [
        provideRouter([
          { path: 'products', component: Products },
          { path: 'products/:id', component: Empty },
        ]),
        { provide: ProductService, useValue: { search } },
        { provide: CartService, useValue: {} },
      ],
    });
  });

  it('shows the first image of a product, or its initial when it has none', async () => {
    const element = await open('/products');
    const cards = element.querySelectorAll('.product-card');

    expect(cards.length).toBe(2);
    expect(cards[0].querySelector('img')?.getAttribute('src')).toBe('/api/media/images/m1');
    expect(cards[0].querySelector('a')?.getAttribute('href')).toBe('/products/p1');
    expect(cards[1].querySelector('img')).toBeNull();
    expect(cards[1].querySelector('.product-initial')?.textContent?.trim()).toBe('C');
  });

  it('reads the filters and the page from the URL', async () => {
    const element = await open('/products?q=lamp&category=HOME&maxPrice=50&sort=priceAsc&page=3');

    expect(search).toHaveBeenCalledTimes(1);
    expect(search).toHaveBeenCalledWith({
      q: 'lamp',
      category: 'HOME',
      minPrice: undefined,
      maxPrice: 50,
      sort: 'priceAsc',
      page: 2,
    });
    expect(element.querySelector<HTMLInputElement>('input[type="search"]')!.value).toBe('lamp');
  });

  it('writes a changed filter to the URL and starts at the first page', async () => {
    const element = await open('/products?category=HOME&page=3');

    await change(element, 'input[type="search"]', 'desk ');

    expect(TestBed.inject(Router).url).toBe('/products?q=desk&category=HOME');
    expect(search).toHaveBeenLastCalledWith(
      expect.objectContaining({ q: 'desk', category: 'HOME', page: 0 }),
    );
    // What the user typed is left alone
    expect(element.querySelector<HTMLInputElement>('input[type="search"]')!.value).toBe('desk ');
  });

  it('keeps the filters when going to another page', async () => {
    search.mockReturnValue(of(page([lamp], 30)));
    const element = await open('/products?q=lamp');

    element.querySelector<HTMLButtonElement>('.mat-mdc-paginator-navigation-next')!.click();
    await harness.fixture.whenStable();

    expect(TestBed.inject(Router).url).toBe('/products?q=lamp&page=2');
    expect(search).toHaveBeenLastCalledWith(expect.objectContaining({ q: 'lamp', page: 1 }));
  });

  it('says so when nothing matches', async () => {
    search.mockReturnValue(of(page([])));
    const element = await open('/products?q=nothing');

    expect(element.textContent).toContain('No products found');
    expect(element.querySelector('mat-paginator')).toBeNull();
  });

  it('can try again after an error', async () => {
    search.mockReturnValueOnce(throwError(() => new Error('down')));
    const element = await open('/products');
    expect(element.querySelector('[role="alert"]')).not.toBeNull();

    element.querySelector<HTMLButtonElement>('[role="alert"] button')!.click();
    await harness.fixture.whenStable();

    expect(element.querySelectorAll('.product-card').length).toBe(2);
  });
});
