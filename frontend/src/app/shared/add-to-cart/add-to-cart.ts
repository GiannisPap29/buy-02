import { Component, inject, input, signal } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router } from '@angular/router';
import { toApiError } from '../../core/http/api-error';
import { Product } from '../../core/models/product';
import { AuthService } from '../../core/services/auth';
import { CartService } from '../../core/services/cart';

// "Add to cart" on the product cards and the product page: adds one item.
// Visitors go to sign-in first and come back; sellers have no cart, so they don't see the button.
@Component({
  selector: 'app-add-to-cart',
  imports: [MatIconModule],
  templateUrl: './add-to-cart.html',
  styleUrl: './add-to-cart.scss',
})
export class AddToCart {
  readonly product = input.required<Product>();

  protected readonly auth = inject(AuthService);
  private readonly cartService = inject(CartService);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);

  protected readonly adding = signal(false);

  protected add(): void {
    if (!this.auth.token()) {
      void this.router.navigate(['/login'], { queryParams: { returnUrl: this.router.url } });
      return;
    }
    const { id, name } = this.product();
    this.adding.set(true);
    this.cartService.add(id, 1).subscribe({
      next: () => {
        this.adding.set(false);
        this.snackBar
          .open(`"${name}" is in your cart.`, 'View cart', {
            duration: 4000,
            panelClass: 'snackbar-success',
          })
          .onAction()
          .subscribe(() => void this.router.navigateByUrl('/cart'));
      },
      error: (error: unknown) => {
        this.adding.set(false);
        this.snackBar.open(toApiError(error).message, undefined, {
          duration: 5000,
          panelClass: 'snackbar-error',
        });
      },
    });
  }
}
