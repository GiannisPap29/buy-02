package com.ecommerce.gateway.error;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.ConnectException;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.web.server.ResponseStatusException;

import com.ecommerce.gateway.security.JsonAuthErrorHandler;
import com.fasterxml.jackson.databind.ObjectMapper;

// Every error the gateway writes itself has the shape { code, message, details }
class GatewayErrorHandlerTest {

    private final JsonErrorWriter writer = new JsonErrorWriter(new ObjectMapper());
    private final GatewayErrorHandler handler = new GatewayErrorHandler(writer);
    private final JsonAuthErrorHandler authHandler = new JsonAuthErrorHandler(writer);
    private final MockServerWebExchange exchange = MockServerWebExchange
            .from(MockServerHttpRequest.get("/api/products"));

    static Stream<Arguments> failures() {
        return Stream.of(
                Arguments.of(new ResponseStatusException(HttpStatus.NOT_FOUND), HttpStatus.NOT_FOUND, "Not Found"),
                Arguments.of(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "no product-service"),
                        HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable"),
                Arguments.of(new ConnectException("refused"), HttpStatus.SERVICE_UNAVAILABLE, "Service Unavailable"),
                Arguments.of(new ResponseStatusException(HttpStatusCode.valueOf(599)),
                        HttpStatus.INTERNAL_SERVER_ERROR, "Internal Server Error"),
                Arguments.of(new IllegalStateException("secret"), HttpStatus.INTERNAL_SERVER_ERROR,
                        "Internal Server Error"));
    }

    @ParameterizedTest
    @MethodSource("failures")
    void writesTheErrorWithoutInternalDetails(Throwable failure, HttpStatus status, String message) {
        handler.handle(exchange, failure).block();

        assertError(status, message);
    }

    @Test
    void leavesAnAlreadySentResponseAlone() {
        exchange.getResponse().setComplete().block();
        IllegalStateException failure = new IllegalStateException("late");

        Throwable result = handler.handle(exchange, failure).materialize().block().getThrowable();

        assertThat(result).isSameAs(failure);
    }

    @Test
    void missingTokenIs401() {
        authHandler.commence(exchange, new InsufficientAuthenticationException("no token")).block();

        assertError(HttpStatus.UNAUTHORIZED, "Authentication required");
        assertThat(exchange.getResponse().getHeaders().getFirst("WWW-Authenticate")).isEqualTo("Bearer");
    }

    @Test
    void invalidTokenIs401() {
        authHandler.commence(exchange, new InvalidBearerTokenException("bad")).block();

        assertError(HttpStatus.UNAUTHORIZED, "Invalid or expired token");
    }

    @Test
    void wrongRoleIs403() {
        authHandler.handle(exchange, new AccessDeniedException("role")).block();

        assertError(HttpStatus.FORBIDDEN, "Access denied");
    }

    private void assertError(HttpStatus status, String message) {
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(status);
        assertThat(exchange.getResponse().getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
        assertThat(exchange.getResponse().getBodyAsString().block()).isEqualTo(
                "{\"code\":\"%s\",\"message\":\"%s\",\"details\":{}}".formatted(status.name(), message));
    }
}
