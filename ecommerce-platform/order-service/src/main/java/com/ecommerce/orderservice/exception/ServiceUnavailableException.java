package com.ecommerce.orderservice.exception;

// 503: product-service can't be reached
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
