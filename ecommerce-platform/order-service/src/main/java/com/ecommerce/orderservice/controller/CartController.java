package com.ecommerce.orderservice.controller;

import com.ecommerce.orderservice.dto.AddItemRequest;
import com.ecommerce.orderservice.dto.CartResponse;
import com.ecommerce.orderservice.dto.ChangeQuantityRequest;
import com.ecommerce.orderservice.service.CartService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

// The signed-in client's own cart (SecurityConfig: CLIENT only). Whose cart it is always comes from the token.
@RestController
@RequestMapping("/api/cart")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public CartResponse get(@AuthenticationPrincipal Jwt jwt) {
        return cartService.get(jwt.getSubject());
    }

    @PostMapping("/items")
    public CartResponse add(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody AddItemRequest request) {
        return cartService.add(jwt.getSubject(), request.productId(), request.quantity());
    }

    @PutMapping("/items/{productId}")
    public CartResponse changeQuantity(@AuthenticationPrincipal Jwt jwt, @PathVariable String productId,
            @Valid @RequestBody ChangeQuantityRequest request) {
        return cartService.changeQuantity(jwt.getSubject(), productId, request.quantity());
    }

    @DeleteMapping("/items/{productId}")
    public CartResponse remove(@AuthenticationPrincipal Jwt jwt, @PathVariable String productId) {
        return cartService.remove(jwt.getSubject(), productId);
    }
}
