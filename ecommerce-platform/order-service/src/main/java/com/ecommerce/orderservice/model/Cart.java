package com.ecommerce.orderservice.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

// One cart per client: the client's id is the document's id. Names, prices and stock are not stored here, they are
// read from product-service whenever the cart is shown (docs/DATA-MODEL.md).
@Document(collection = "carts")
public record Cart(@Id String userId, List<CartItem> items, Instant updatedAt) {

    public static Cart empty(String userId) {
        return new Cart(userId, List.of(), null);
    }

    public boolean contains(String productId) {
        return items.stream().anyMatch(item -> item.productId().equals(productId));
    }
}
