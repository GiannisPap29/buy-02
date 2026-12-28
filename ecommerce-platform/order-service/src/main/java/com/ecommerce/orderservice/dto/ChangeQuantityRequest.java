package com.ecommerce.orderservice.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

// Body of PUT /api/cart/items/{productId}: the new quantity, not a difference
public record ChangeQuantityRequest(@NotNull @Min(1) @Max(1000) Integer quantity) {
}
