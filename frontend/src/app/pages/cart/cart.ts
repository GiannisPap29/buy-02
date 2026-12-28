import { CurrencyPipe } from '@angular/common';
import { Component, computed, inject, signal } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { Observable } from 'rxjs';
import { toApiError } from '../../core/http/api-error';
import { Cart as CartContent, CartItem } from '../../core/models/cart';
import { CartService } from '../../core/services/cart';

// The client's cart: change quantities, remove products, see the totals (R2-FE-02)
@Component({
  selector: 'app-cart',
  imports: [CurrencyPipe, MatIconModule, RouterLink],
  templateUrl: './cart.html',
  styleUrl: './cart.scss',
})
export class Cart {
  private readonly cartService = inject(CartService);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly cart = this.cartService.cart;
  protected readonly count = this.cartService.count;
  protected readonly errorMessage = signal('');
  // One change at a time: the buttons wait for the answer, which holds the new totals
  protected readonly saving = signal(false);
  protected readonly hasProblems = computed(
    () => this.cart()?.items.some((item) => item.quantity > item.stock) ?? false,
  );

  constructor() {
    this.load();
  }

  // Prices and stock may have changed since the cart was last read
  protected load(): void {
    this.errorMessage.set('');
    this.cartService.load().subscribe({
      error: (error: unknown) => this.errorMessage.set(toApiError(error).message),
    });
  }

  protected step(item: CartItem, difference: number): void {
    this.save(this.cartService.changeQuantity(item.productId, item.quantity + difference));
  }

  protected typeQuantity(item: CartItem, field: HTMLInputElement): void {
    const quantity = field.valueAsNumber;
    if (Number.isInteger(quantity) && quantity >= 1 && quantity !== item.quantity) {
      this.save(this.cartService.changeQuantity(item.productId, quantity), field, item);
    } else {
      field.value = String(item.quantity);
    }
  }

  // More in the cart than the seller has left
  protected useStock(item: CartItem): void {
    this.save(this.cartService.changeQuantity(item.productId, item.stock));
  }

  protected remove(item: CartItem): void {
    this.save(this.cartService.remove(item.productId));
  }

  private save(change: Observable<CartContent>, field?: HTMLInputElement, item?: CartItem): void {
    this.saving.set(true);
    change.subscribe({
      next: () => this.saving.set(false),
      error: (error: unknown) => {
        this.saving.set(false);
        if (field && item) {
          field.value = String(item.quantity);
        }
        this.snackBar.open(toApiError(error).message, undefined, {
          duration: 5000,
          panelClass: 'snackbar-error',
        });
      },
    });
  }
}
