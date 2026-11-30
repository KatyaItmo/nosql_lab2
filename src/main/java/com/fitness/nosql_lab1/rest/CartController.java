package com.fitness.nosql_lab1.rest;

import com.fitness.nosql_lab1.dtos.CartDto;
import com.fitness.nosql_lab1.services.CartService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
@RequiredArgsConstructor
public class CartController {

    private final CartService cartService;

    @GetMapping
    public ResponseEntity<CartDto.CartResponse> getCart(
            Authentication authentication,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(cartService.getCart(authentication.getName(), node));
    }

    @PostMapping("/items")
    public ResponseEntity<CartDto.CartResponse> addItem(
            Authentication authentication,
            @RequestParam String productId,
            @RequestParam(defaultValue = "1") int quantity,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(cartService.addItem(authentication.getName(), productId, quantity, node));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<CartDto.CartResponse> removeItem(
            Authentication authentication,
            @PathVariable String productId,
            @RequestParam(defaultValue = "1") int node
    ) {
        return ResponseEntity.ok(cartService.removeItem(authentication.getName(), productId, node));
    }

    @DeleteMapping
    public ResponseEntity<Void> clearCart(Authentication authentication) {
        cartService.clearCart(authentication.getName());
        return ResponseEntity.noContent().build();
    }
}
