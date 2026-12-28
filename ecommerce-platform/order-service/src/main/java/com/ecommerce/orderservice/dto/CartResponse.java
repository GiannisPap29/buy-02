package com.ecommerce.orderservice.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

public record CartResponse(List<CartItemResponse> items, BigDecimal total) {

    public static CartResponse of(List<CartItemResponse> items) {
        BigDecimal total = items.stream().map(CartItemResponse::subtotal).filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
        return new CartResponse(items, total);
    }
}
