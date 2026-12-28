import { HttpClient } from '@angular/common/http';
import { inject, Service } from '@angular/core';
import { EMPTY, expand, Observable, reduce } from 'rxjs';
import { Product, ProductPage, ProductRequest, ProductSearch } from '../models/product';

@Service()
export class ProductService {
  private readonly http = inject(HttpClient);
  private readonly apiUrl = '/api/products';

  search(search: ProductSearch = {}): Observable<ProductPage> {
    // Filters that aren't set are left out of the URL
    const params = Object.fromEntries(
      Object.entries(search).filter(([, value]) => value !== undefined),
    );
    return this.http.get<ProductPage>(this.apiUrl, { params });
  }

  // The seller pages: all of this seller's products, read page by page
  getProductsOf(userId: string): Observable<Product[]> {
    const size = 100; // the most the API returns at once
    return this.search({ userId, size }).pipe(
      expand(({ page, total }) =>
        (page + 1) * size < total ? this.search({ userId, size, page: page + 1 }) : EMPTY,
      ),
      reduce((products, { items }) => [...products, ...items], [] as Product[]),
    );
  }

  getProduct(id: string): Observable<Product> {
    return this.http.get<Product>(`${this.apiUrl}/${id}`);
  }

  create(request: ProductRequest): Observable<Product> {
    return this.http.post<Product>(this.apiUrl, request);
  }

  update(id: string, request: ProductRequest): Observable<Product> {
    return this.http.put<Product>(`${this.apiUrl}/${id}`, request);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.apiUrl}/${id}`);
  }
}
