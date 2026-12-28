// One line of the cart with the product as it is now. A product deleted by its seller has no name, price or
// subtotal, and stock 0: it can only be removed.
export interface CartItem {
  productId: string;
  name: string | null;
  price: number | null;
  imageUrl: string | null;
  stock: number;
  quantity: number;
  subtotal: number | null;
}

export interface Cart {
  items: CartItem[];
  total: number;
}
