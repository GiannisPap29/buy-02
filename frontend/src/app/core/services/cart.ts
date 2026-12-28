import { HttpClient } from '@angular/common/http';
import { computed, inject, Service, signal } from '@angular/core';
import { toObservable } from '@angular/core/rxjs-interop';
import { catchError, EMPTY, Observable, switchMap, tap } from 'rxjs';
import { Cart } from '../models/cart';
import { AuthService } from './auth';

// The signed-in client's cart, shared by the navigation, the product pages and the cart page.
// Every call of the cart API answers with the whole cart, which replaces the one kept here.
@Service()
export class CartService {
  private readonly http = inject(HttpClient);
  private readonly auth = inject(AuthService);
  private readonly apiUrl = '/api/cart';

  private readonly current = signal<Cart | null>(null);
  private readonly clientId = computed(() =>
    this.auth.role() === 'CLIENT' ? (this.auth.currentSession()?.userId ?? null) : null,
  );

  // null until it's loaded, and for everyone who isn't a signed-in client
  readonly cart = this.current.asReadonly();
  readonly count = computed(
    () => this.current()?.items.reduce((sum, item) => sum + item.quantity, 0) ?? 0,
  );

  constructor() {
    // Another user (or nobody) signed in: forget the old cart, then load the new one for the navigation's count.
    // A failure stays silent here; the cart page shows its own error.
    toObservable(this.clientId)
      .pipe(
        tap(() => this.current.set(null)),
        switchMap((clientId) => (clientId ? this.load().pipe(catchError(() => EMPTY)) : EMPTY)),
      )
      .subscribe();
  }

  load(): Observable<Cart> {
    return this.keep(this.http.get<Cart>(this.apiUrl));
  }

  // Adds to the quantity that is already in the cart
  add(productId: string, quantity: number): Observable<Cart> {
    return this.keep(this.http.post<Cart>(`${this.apiUrl}/items`, { productId, quantity }));
  }

  changeQuantity(productId: string, quantity: number): Observable<Cart> {
    return this.keep(this.http.put<Cart>(`${this.apiUrl}/items/${productId}`, { quantity }));
  }

  remove(productId: string): Observable<Cart> {
    return this.keep(this.http.delete<Cart>(`${this.apiUrl}/items/${productId}`));
  }

  private keep(request: Observable<Cart>): Observable<Cart> {
    return request.pipe(tap((cart) => this.current.set(cart)));
  }
}
