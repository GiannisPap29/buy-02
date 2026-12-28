import { HttpErrorResponse } from '@angular/common/http';
import { TestBed } from '@angular/core/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { provideRouter, Router } from '@angular/router';
import { of, throwError } from 'rxjs';
import { vi } from 'vitest';
import { Role } from '../../core/models/auth';
import { Product } from '../../core/models/product';
import { AuthService } from '../../core/services/auth';
import { CartService } from '../../core/services/cart';
import { AddToCart } from './add-to-cart';

describe('AddToCart', () => {
  const add = vi.fn();
  const open = vi.fn();
  const navigate = vi.fn();
  const navigateByUrl = vi.fn();

  async function render(role: Role | null, quantity = 3): Promise<HTMLButtonElement | null> {
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: { role: () => role, token: () => role && 'token' } },
        { provide: CartService, useValue: { add } },
        { provide: MatSnackBar, useValue: { open } },
      ],
    });
    const router = TestBed.inject(Router);
    vi.spyOn(router, 'navigate').mockImplementation(navigate);
    vi.spyOn(router, 'navigateByUrl').mockImplementation(navigateByUrl);
    const fixture = TestBed.createComponent(AddToCart);
    fixture.componentRef.setInput('product', { id: 'p1', name: 'Lamp', quantity } as Product);
    await fixture.whenStable();
    return (fixture.nativeElement as HTMLElement).querySelector('button');
  }

  beforeEach(() => {
    vi.clearAllMocks();
    open.mockReturnValue({ onAction: () => of(undefined) });
  });

  it('adds one item and offers the cart', async () => {
    add.mockReturnValue(of({ items: [], total: 0 }));
    (await render('CLIENT'))!.click();

    expect(add).toHaveBeenCalledWith('p1', 1);
    expect(open.mock.calls[0][0]).toContain('Lamp');
    expect(navigateByUrl).toHaveBeenCalledWith('/cart');
  });

  it('shows why a product was not added', async () => {
    const error = { code: 'CONFLICT', message: 'Only 3 in stock', details: {} };
    add.mockReturnValue(throwError(() => new HttpErrorResponse({ status: 409, error })));
    const button = (await render('CLIENT'))!;
    button.click();

    expect(open.mock.calls[0][0]).toBe('Only 3 in stock');
    expect(button.disabled).toBe(false);
  });

  it('sends visitors to sign-in and back', async () => {
    (await render(null))!.click();

    expect(add).not.toHaveBeenCalled();
    expect(navigate).toHaveBeenCalledWith(['/login'], { queryParams: { returnUrl: '/' } });
  });

  it('is hidden for sellers and disabled when sold out', async () => {
    expect(await render('SELLER')).toBeNull();
    TestBed.resetTestingModule();
    expect((await render('CLIENT', 0))!.disabled).toBe(true);
  });
});
