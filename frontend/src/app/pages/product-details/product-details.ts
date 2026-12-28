import { CurrencyPipe } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { Title } from '@angular/platform-browser';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { toApiError } from '../../core/http/api-error';
import { CATEGORY_LABELS, Product } from '../../core/models/product';
import { ProductService } from '../../core/services/product';
import { AddToCart } from '../../shared/add-to-cart/add-to-cart';

// One product with all its images (/products/:id), public
@Component({
  selector: 'app-product-details',
  imports: [AddToCart, CurrencyPipe, MatIconModule, RouterLink],
  templateUrl: './product-details.html',
  styleUrl: './product-details.scss',
})
export class ProductDetails {
  private readonly productService = inject(ProductService);
  private readonly title = inject(Title);
  private readonly productId = inject(ActivatedRoute).snapshot.paramMap.get('id')!;

  protected readonly categoryLabels = CATEGORY_LABELS;
  protected readonly product = signal<Product | null>(null);
  protected readonly selectedImage = signal<string | null>(null);
  protected readonly errorMessage = signal('');

  constructor() {
    this.productService.getProduct(this.productId).subscribe({
      next: (product) => {
        this.product.set(product);
        this.selectedImage.set(product.imageUrls[0] ?? null);
        this.title.setTitle(`${product.name} | Market`);
      },
      error: (error: unknown) =>
        this.errorMessage.set(
          toApiError(error, { 404: 'This product does not exist any more.' }).message,
        ),
    });
  }
}
