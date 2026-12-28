package com.ecommerce.gateway.error;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.web.reactive.error.ErrorWebExceptionHandler;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.ConnectException;

// Errors of the gateway itself, before or instead of a service's answer: 404 for a path without a route, 503 when a
// service is not registered or refuses the connection. Replaces Spring Boot's default error body.
@Component
@Order(-2)
public class GatewayErrorHandler implements ErrorWebExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GatewayErrorHandler.class);

    private final JsonErrorWriter errorWriter;

    public GatewayErrorHandler(JsonErrorWriter errorWriter) {
        this.errorWriter = errorWriter;
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, Throwable exception) {
        if (exchange.getResponse().isCommitted()) {
            return Mono.error(exception);
        }
        HttpStatus status = statusOf(exception);
        if (status.is5xxServerError()) {
            log.error("{} for {}", status, exchange.getRequest().getPath(), exception);
        }
        // Only the general text: the exception's own message names internal services
        return errorWriter.write(exchange.getResponse(), status, status.getReasonPhrase());
    }

    private static HttpStatus statusOf(Throwable exception) {
        HttpStatus status = null;
        if (exception instanceof ResponseStatusException responseStatus) {
            status = HttpStatus.resolve(responseStatus.getStatusCode().value());
        } else if (exception instanceof ConnectException) {
            status = HttpStatus.SERVICE_UNAVAILABLE;
        }
        return status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status;
    }
}
