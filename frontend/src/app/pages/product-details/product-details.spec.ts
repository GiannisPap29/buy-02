import { HttpErrorResponse } from '@angular/common/http';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { CartService } from '../../core/services/cart';
import { ProductService } from '../../core/services/product';
import { ProductDetails } from './product-details';

describe('ProductDetails', () => {
  const getProduct = vi.fn();

  async function render(): Promise<{
    fixture: ComponentFixture<ProductDetails>;
    element: HTMLElement;
  }> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: ProductService, useValue: { getProduct } },
        { provide: CartService, useValue: {} },
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { paramMap: convertToParamMap({ id: 'p1' }) } },
        },
      ],
    });
    const fixture = TestBed.createComponent(ProductDetails);
    await fixture.whenStable();
    return { fixture, element: fixture.nativeElement };
  }

  it('shows the product and switches between its images', async () => {
    getProduct.mockReturnValue(
      of({
        id: 'p1',
        name: 'Lamp',
        description: 'LED',
        price: 20,
        quantity: 0,
        category: 'HOME',
        userId: 's1',
        imageUrls: ['/api/media/images/m1', '/api/media/images/m2'],
      }),
    );
    const { fixture, element } = await render();

    expect(getProduct).toHaveBeenCalledWith('p1');
    expect(element.querySelector('h1')?.textContent).toBe('Lamp');
    expect(element.textContent).toContain('Out of stock');

    element.querySelectorAll<HTMLButtonElement>('.thumbnails button')[1].click();
    await fixture.whenStable();

    expect(element.querySelector('.main-image img')?.getAttribute('src')).toBe(
      '/api/media/images/m2',
    );
  });

  it("explains when the product doesn't exist", async () => {
    getProduct.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 404 })));
    const { element } = await render();

    expect(element.querySelector('[role="alert"]')?.textContent).toContain('does not exist');
  });
});
