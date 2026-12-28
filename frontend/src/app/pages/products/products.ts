import { CurrencyPipe, NgOptimizedImage, ViewportScroller } from '@angular/common';
import { Component, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { NonNullableFormBuilder, ReactiveFormsModule } from '@angular/forms';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatSliderModule } from '@angular/material/slider';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { BehaviorSubject, catchError, combineLatest, debounceTime, of, switchMap, tap } from 'rxjs';
import { toApiError } from '../../core/http/api-error';
import { CATEGORY_LABELS, ProductPage } from '../../core/models/product';
import { ProductService } from '../../core/services/product';
import { AddToCart } from '../../shared/add-to-cart/add-to-cart';
import {
  filtersFrom,
  NO_FILTERS,
  pageFrom,
  PRICE_LIMIT,
  SORT_LABELS,
  toQueryParams,
  toSearch,
} from './product-query';

// Product search (R2-FE-01): keyword, category, price range, sort and pages.
// The filter form writes to the page URL, and the URL decides what is loaded.
@Component({
  selector: 'app-products',
  imports: [
    AddToCart,
    CurrencyPipe,
    NgOptimizedImage,
    ReactiveFormsModule,
    RouterLink,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatSliderModule,
  ],
  templateUrl: './products.html',
  styleUrl: './products.scss',
})
export class Products {
  private readonly productService = inject(ProductService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly scroller = inject(ViewportScroller);

  protected readonly categoryLabels = CATEGORY_LABELS;
  protected readonly categories = Object.entries(CATEGORY_LABELS);
  protected readonly sorts = Object.entries(SORT_LABELS);
  protected readonly priceLimit = PRICE_LIMIT;

  protected readonly filters = inject(NonNullableFormBuilder).group(NO_FILTERS);
  // null until the first answer; afterwards the old results stay visible while new ones load
  protected readonly results = signal<ProductPage | null>(null);
  protected readonly loading = signal(true);
  protected readonly errorMessage = signal('');

  private readonly retry = new BehaviorSubject<void>(undefined);
  // True while the form itself changes the URL: the form must not be overwritten then, the user may still be typing
  private urlFromForm = false;

  constructor() {
    combineLatest([this.route.queryParamMap, this.retry])
      .pipe(
        tap(([params]) => {
          if (!this.urlFromForm) {
            this.filters.setValue(filtersFrom(params), { emitEvent: false });
          }
          this.loading.set(true);
          this.errorMessage.set('');
        }),
        switchMap(([params]) =>
          this.productService
            .search({ ...toSearch(filtersFrom(params)), page: pageFrom(params) })
            .pipe(
              catchError((error: unknown) => {
                this.errorMessage.set(toApiError(error).message);
                return of(null);
              }),
            ),
        ),
        takeUntilDestroyed(),
      )
      .subscribe((page) => {
        this.results.set(page);
        this.loading.set(false);
      });

    this.filters.valueChanges
      .pipe(debounceTime(300), takeUntilDestroyed())
      .subscribe(() => this.applyFilters());
  }

  protected applyFilters(): void {
    this.urlFromForm = true;
    // A changed filter starts again at the first page and doesn't add a step to the browser history
    void this.router
      .navigate([], {
        relativeTo: this.route,
        queryParams: toQueryParams(this.filters.getRawValue()),
        replaceUrl: true,
      })
      .finally(() => (this.urlFromForm = false));
  }

  protected clearFilters(): void {
    this.filters.reset();
  }

  protected goToPage(event: PageEvent): void {
    void this.router
      .navigate([], {
        relativeTo: this.route,
        queryParams: { page: event.pageIndex > 0 ? event.pageIndex + 1 : null },
        queryParamsHandling: 'merge',
      })
      .then(() => this.scroller.scrollToPosition([0, 0]));
  }

  protected reload(): void {
    this.retry.next();
  }
}
