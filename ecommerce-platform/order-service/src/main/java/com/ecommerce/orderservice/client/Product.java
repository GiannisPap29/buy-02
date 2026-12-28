package com.ecommerce.orderservice.client;

import java.util.List;

// The fields of product-service's ProductResponse that a cart needs; quantity is the stock
public record Product(String id, String name, Double price, Integer quantity, List<String> imageUrls) {

    public String coverImage() {
        return imageUrls == null || imageUrls.isEmpty() ? null : imageUrls.getFirst();
    }
}
