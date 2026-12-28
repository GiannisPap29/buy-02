package com.ecommerce.orderservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

// Body of POST /api/cart/items. The pattern keeps anything but an id out of the call to product-service.
public record AddItemRequest(
        @NotNull @Pattern(regexp = "[A-Za-z0-9-]{1,64}", message = "must be a product id") String productId,
        @NotNull @Min(1) @Max(1000) Integer quantity) {
}
