package com.ecommerce.orderservice.service;

import com.ecommerce.orderservice.client.Product;
import com.ecommerce.orderservice.client.ProductClient;
import com.ecommerce.orderservice.dto.CartItemResponse;
import com.ecommerce.orderservice.dto.CartResponse;
import com.ecommerce.orderservice.exception.ConflictException;
import com.ecommerce.orderservice.exception.NotFoundException;
import com.ecommerce.orderservice.model.Cart;
import com.ecommerce.orderservice.repository.CartRepository;
import org.springframework.stereotype.Service;

// Every method returns the whole cart as it is afterwards, so the client never needs a second request.
@Service
public class CartService {

    // Showing a cart asks product-service once per product: this keeps it fast
    static final int MAX_PRODUCTS = 50;

    private final CartRepository cartRepository;
    private final ProductClient productClient;

    public CartService(CartRepository cartRepository, ProductClient productClient) {
        this.cartRepository = cartRepository;
        this.productClient = productClient;
    }

    public CartResponse get(String userId) {
        return CartResponse.of(cartRepository.find(userId).items().stream()
                .map(item -> productClient.find(item.productId())
                        .map(product -> CartItemResponse.of(item, product))
                        .orElseGet(() -> CartItemResponse.deleted(item)))
                .toList());
    }

    // Adding a product that is already in the cart raises its quantity
    public CartResponse add(String userId, String productId, int quantity) {
        int stock = stockOf(productId);
        Cart cart = cartRepository.find(userId);
        if (cart.items().size() >= MAX_PRODUCTS && !cart.contains(productId)) {
            throw new ConflictException("The cart is full (max " + MAX_PRODUCTS + " products)");
        }
        if (!cartRepository.add(userId, productId, quantity, stock)) {
            throw notEnough(stock);
        }
        return get(userId);
    }

    public CartResponse changeQuantity(String userId, String productId, int quantity) {
        int stock = stockOf(productId);
        if (quantity > stock) {
            throw notEnough(stock);
        }
        if (!cartRepository.changeQuantity(userId, productId, quantity)) {
            throw new NotFoundException("Product is not in the cart");
        }
        return get(userId);
    }

    // Removing a product that isn't in the cart (any more) is fine: the result is the same
    public CartResponse remove(String userId, String productId) {
        cartRepository.remove(userId, productId);
        return get(userId);
    }

    // The cart reserves nothing: checkout checks the stock again
    private int stockOf(String productId) {
        return productClient.find(productId).map(Product::quantity)
                .orElseThrow(() -> new NotFoundException("Product not found"));
    }

    private static ConflictException notEnough(int stock) {
        return new ConflictException(stock == 0 ? "Out of stock" : "Only " + stock + " in stock");
    }
}
