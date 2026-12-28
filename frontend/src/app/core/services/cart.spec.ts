import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { Cart } from '../models/cart';
import { LoginResponse, Role } from '../models/auth';
import { AuthService } from './auth';
import { CartService } from './cart';

function cartWith(quantity: number): Cart {
  return {
    items: [
      {
        productId: 'p1',
        name: 'Lamp',
        price: 20,
        imageUrl: null,
        stock: 9,
        quantity,
        subtotal: 20 * quantity,
      },
    ],
    total: 20 * quantity,
  };
}

describe('CartService', () => {
  const session = signal<Partial<LoginResponse> | null>(null);
  const role = signal<Role | null>(null);
  let service: CartService;
  let http: HttpTestingController;

  function signIn(userId: string | null, as: Role | null): void {
    session.set(userId ? { userId } : null);
    role.set(as);
    TestBed.tick();
  }

  beforeEach(() => {
    session.set(null);
    role.set(null);
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: { currentSession: session, role } },
      ],
    });
    service = TestBed.inject(CartService);
    http = TestBed.inject(HttpTestingController);
    TestBed.tick();
  });

  afterEach(() => http.verify());

  it('loads the cart of a client and forgets it on sign-out', () => {
    signIn('c1', 'CLIENT');
    http.expectOne('/api/cart').flush(cartWith(3));
    expect(service.count()).toBe(3);

    signIn(null, null);
    expect(service.cart()).toBeNull();
    expect(service.count()).toBe(0);
  });

  it('asks nothing for visitors and sellers', () => {
    signIn('s1', 'SELLER');
    http.expectNone('/api/cart');
    expect(service.cart()).toBeNull();
  });

  it('still loads the next cart after a failure', () => {
    signIn('c1', 'CLIENT');
    http.expectOne('/api/cart').flush({}, { status: 503, statusText: 'Unavailable' });

    signIn('c2', 'CLIENT');
    http.expectOne('/api/cart').flush(cartWith(1));
    expect(service.count()).toBe(1);
  });

  it('keeps the cart that every change answers with', () => {
    service.add('p1', 2).subscribe();
    const add = http.expectOne('/api/cart/items');
    expect(add.request.method).toBe('POST');
    expect(add.request.body).toEqual({ productId: 'p1', quantity: 2 });
    add.flush(cartWith(2));
    expect(service.count()).toBe(2);

    service.changeQuantity('p1', 5).subscribe();
    const change = http.expectOne('/api/cart/items/p1');
    expect(change.request.method).toBe('PUT');
    expect(change.request.body).toEqual({ quantity: 5 });
    change.flush(cartWith(5));
    expect(service.count()).toBe(5);

    service.remove('p1').subscribe();
    const remove = http.expectOne('/api/cart/items/p1');
    expect(remove.request.method).toBe('DELETE');
    remove.flush({ items: [], total: 0 });
    expect(service.count()).toBe(0);
  });
});
