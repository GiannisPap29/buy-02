package com.ecommerce.gateway.security;

import com.ecommerce.gateway.error.JsonErrorWriter;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

// Writes 401/403 from the security filters as JSON.
@Component
public class JsonAuthErrorHandler implements ServerAuthenticationEntryPoint, ServerAccessDeniedHandler {

    private final JsonErrorWriter errorWriter;

    public JsonAuthErrorHandler(JsonErrorWriter errorWriter) {
        this.errorWriter = errorWriter;
    }

    // 401: no token, or an invalid / expired one
    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException exception) {
        String message = exception instanceof InvalidBearerTokenException
                ? "Invalid or expired token"
                : "Authentication required";
        exchange.getResponse().getHeaders().set(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return errorWriter.write(exchange.getResponse(), HttpStatus.UNAUTHORIZED, message);
    }

    // 403: valid token, but not allowed
    @Override
    public Mono<Void> handle(ServerWebExchange exchange, AccessDeniedException exception) {
        return errorWriter.write(exchange.getResponse(), HttpStatus.FORBIDDEN, "Access denied");
    }
}
