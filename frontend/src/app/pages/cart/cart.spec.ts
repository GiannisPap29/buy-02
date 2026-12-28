import { HttpErrorResponse } from '@angular/common/http';
import { signal } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { provideRouter } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { Cart as CartContent, CartItem } from '../../core/models/cart';
import { CartService } from '../../core/services/cart';
import { Cart } from './cart';

const lamp: CartItem = {
  productId: 'p1',
  name: 'Lamp',
  price: 20,
  imageUrl: '/api/media/images/m1',
  stock: 5,
  quantity: 2,
  subtotal: 40,
};
const gone: CartItem = {
  productId: 'p2',
  name: null,
  price: null,
  imageUrl: null,
  stock: 0,
  quantity: 1,
  subtotal: null,
};

describe('Cart', () => {
  const cart = signal<CartContent | null>(null);
  const load = vi.fn();
  const changeQuantity = vi.fn();
  const remove = vi.fn();
  const open = vi.fn();
  let fixture: ComponentFixture<Cart>;

  async function render(items: CartItem[] | null): Promise<HTMLElement> {
    cart.set(items && { items, total: 40 });
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        {
          provide: CartService,
          useValue: { cart, count: signal(3), load, changeQuantity, remove },
        },
        { provide: MatSnackBar, useValue: { open } },
      ],
    });
    fixture = TestBed.createComponent(Cart);
    await fixture.whenStable();
    return fixture.nativeElement;
  }

  function button(element: HTMLElement, label: string): HTMLButtonElement {
    return element.querySelector<HTMLButtonElement>(`button[aria-label="${label}"]`)!;
  }

  async function type(element: HTMLElement, value: string): Promise<HTMLInputElement> {
    const field = element.querySelector('input')!;
    field.value = value;
    field.dispatchEvent(new Event('change'));
    await fixture.whenStable();
    return field;
  }

  beforeEach(() => {
    vi.clearAllMocks();
    for (const call of [load, changeQuantity, remove]) {
      call.mockReturnValue(of({ items: [], total: 0 }));
    }
  });

  it('shows the products with subtotal and total', async () => {
    const element = await render([lamp]);

    expect(load).toHaveBeenCalledTimes(1);
    expect(element.querySelector('.cart-info a')?.getAttribute('href')).toBe('/products/p1');
    expect(element.querySelector('.cart-subtotal')?.textContent).toContain('40.00');
    expect(element.querySelector('.cart-total')?.textContent).toContain('3 items');
    expect(element.querySelector('.cart-problem')).toBeNull();
  });

  it('changes the quantity with the buttons and by typing', async () => {
    const element = await render([lamp]);

    button(element, 'One more').click();
    expect(changeQuantity).toHaveBeenLastCalledWith('p1', 3);
    button(element, 'One less').click();
    expect(changeQuantity).toHaveBeenLastCalledWith('p1', 1);
    await type(element, '4');
    expect(changeQuantity).toHaveBeenLastCalledWith('p1', 4);
  });

  it('puts the old quantity back when the new one is invalid or refused', async () => {
    const element = await render([lamp]);

    expect((await type(element, '0')).value).toBe('2');
    expect(changeQuantity).not.toHaveBeenCalled();

    const error = { code: 'CONFLICT', message: 'Only 5 in stock', details: {} };
    changeQuantity.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 409, error })));
    expect((await type(element, '9')).value).toBe('2');
    expect(open.mock.calls[0][0]).toBe('Only 5 in stock');
  });

  it('offers the remaining stock when the cart holds more', async () => {
    const element = await render([{ ...lamp, stock: 1 }]);

    expect(element.textContent).toContain('Only 1 left');
    element.querySelector<HTMLButtonElement>('.cart-problem button')!.click();
    expect(changeQuantity).toHaveBeenCalledWith('p1', 1);
  });

  it('only lets a deleted product be removed', async () => {
    const element = await render([gone]);

    expect(element.textContent).toContain('no longer available');
    expect(element.querySelector('input')).toBeNull();
    button(element, 'Remove unavailable product').click();
    expect(remove).toHaveBeenCalledWith('p2');
  });

  it('shows the empty cart', async () => {
    const element = await render([]);

    expect(element.textContent).toContain('Your cart is empty');
  });

  it('shows an error and tries again', async () => {
    load.mockReturnValueOnce(throwError(() => new HttpErrorResponse({ status: 503 })));
    const element = await render(null);

    expect(element.querySelector('[role="alert"]')?.textContent).toContain('unavailable');
    element.querySelector<HTMLButtonElement>('.soft-button')!.click();
    expect(load).toHaveBeenCalledTimes(2);
  });
});
