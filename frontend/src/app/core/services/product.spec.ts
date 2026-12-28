import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { ProductRequest } from '../models/product';
import { ProductService } from './product';

describe('ProductService', () => {
  let service: ProductService;
  let http: HttpTestingController;
  const body: ProductRequest = {
    name: 'Lamp',
    description: 'LED',
    price: 20,
    quantity: 2,
    category: 'HOME',
  };

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting()],
    });
    service = TestBed.inject(ProductService);
    http = TestBed.inject(HttpTestingController);
  });

  afterEach(() => http.verify());

  it('sends only the filters that are set', () => {
    service.search({ q: 'lamp', category: undefined, minPrice: 0 }).subscribe();
    http.expectOne('/api/products?q=lamp&minPrice=0').flush({});
  });

  it('collects all pages of one seller’s products', () => {
    const lamp = { id: 'p1', ...body, userId: 's1', imageUrls: [] };
    const chair = { ...lamp, id: 'p2' };
    let products: unknown;
    service.getProductsOf('s1').subscribe((result) => (products = result));

    http
      .expectOne('/api/products?userId=s1&size=100')
      .flush({ items: [lamp], page: 0, size: 100, total: 101 });
    http
      .expectOne('/api/products?userId=s1&size=100&page=1')
      .flush({ items: [chair], page: 1, size: 100, total: 101 });

    expect(products).toEqual([lamp, chair]);
  });

  it('creates, updates and deletes with POST, PUT and DELETE', () => {
    service.create(body).subscribe();
    const create = http.expectOne('/api/products');
    expect(create.request.method).toBe('POST');
    expect(create.request.body).toEqual(body);
    create.flush({});

    service.update('p1', body).subscribe();
    expect(http.expectOne('/api/products/p1').request.method).toBe('PUT');

    service.delete('p1').subscribe();
    expect(http.expectOne('/api/products/p1').request.method).toBe('DELETE');
  });
});
