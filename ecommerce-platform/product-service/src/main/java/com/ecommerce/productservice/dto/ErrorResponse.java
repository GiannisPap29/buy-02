package com.ecommerce.productservice.dto;

import org.springframework.http.HttpStatus;

import java.util.Map;

// The body of every error (ADR-023): code = the name of the HTTP status (e.g. NOT_FOUND), message = text for people,
// details = one message per invalid field, empty when there is nothing to add.
public record ErrorResponse(String code, String message, Map<String, String> details) {

    public ErrorResponse(int status, String message, Map<String, String> details) {
        this(HttpStatus.valueOf(status).name(), message, details == null ? Map.of() : details);
    }
}
