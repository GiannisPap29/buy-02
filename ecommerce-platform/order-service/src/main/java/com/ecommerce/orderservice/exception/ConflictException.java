package com.ecommerce.orderservice.exception;

// 409: the request is valid but doesn't fit the current stock or cart
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
