package com.ecommerce.orderservice.dto;

import com.ecommerce.orderservice.client.Product;
import com.ecommerce.orderservice.model.CartItem;

import java.math.BigDecimal;
import java.math.RoundingMode;

// One line of the cart with the product as it is now. stock can be lower than quantity when others bought it meanwhile.
// A product deleted by its seller has stock 0 and no name, price or subtotal.
public record CartItemResponse(String productId, String name, BigDecimal price, String imageUrl, int stock,
        int quantity, BigDecimal subtotal) {

    public static CartItemResponse of(CartItem item, Product product) {
        BigDecimal price = BigDecimal.valueOf(product.price()).setScale(2, RoundingMode.HALF_UP);
        return new CartItemResponse(item.productId(), product.name(), price, product.coverImage(), product.quantity(),
                item.quantity(), price.multiply(BigDecimal.valueOf(item.quantity())));
    }

    public static CartItemResponse deleted(CartItem item) {
        return new CartItemResponse(item.productId(), null, null, null, 0, item.quantity(), null);
    }
}
