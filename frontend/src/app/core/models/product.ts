export type ProductCategory =
  'ELECTRONICS' | 'FASHION' | 'HOME' | 'BEAUTY' | 'SPORTS' | 'BOOKS' | 'TOYS' | 'OTHER';

// Display names, in the order the lists show them. Same values as product-service's Category.
export const CATEGORY_LABELS: Readonly<Record<ProductCategory, string>> = {
  ELECTRONICS: 'Electronics',
  FASHION: 'Fashion',
  HOME: 'Home',
  BEAUTY: 'Beauty',
  SPORTS: 'Sports',
  BOOKS: 'Books',
  TOYS: 'Toys',
  OTHER: 'Other',
};

export interface Product {
  id: string;
  name: string;
  description: string | null;
  price: number;
  quantity: number;
  category: ProductCategory;
  userId: string;
  // /api/media/images/{id} URLs in upload order (the first is the cover), linked by the backend (Kafka)
  imageUrls: string[];
}

// Body of POST /api/products and PUT /api/products/{id}. The owner comes from the token, not from here.
export interface ProductRequest {
  name: string;
  description: string;
  price: number;
  quantity: number;
  category: ProductCategory;
}

export type ProductSort = 'newest' | 'priceAsc' | 'priceDesc';

// Query of GET /api/products (ADR-024): every filter is optional, page starts at 0
export interface ProductSearch {
  q?: string;
  category?: ProductCategory;
  minPrice?: number;
  maxPrice?: number;
  userId?: string;
  sort?: ProductSort;
  page?: number;
  size?: number;
}

export interface ProductPage {
  items: Product[];
  page: number;
  size: number;
  total: number;
}
