package com.ecommerce.orderservice.exception;

// 404: the product doesn't exist, or isn't in the cart
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
