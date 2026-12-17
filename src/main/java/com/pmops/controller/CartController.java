package com.pmops.controller;

import com.pmops.dto.CartItemRequest;
import com.pmops.dto.CartResponse;
import com.pmops.dto.CartValidationResponse;
import com.pmops.dto.UpdateCartItemRequest;
import com.pmops.security.SecurityUtils;
import com.pmops.service.CartService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cart")
@PreAuthorize("hasAnyRole('USER', 'ADMIN', 'SUPER_ADMIN')")
public class CartController {

    private final CartService cartService;

    public CartController(CartService cartService) {
        this.cartService = cartService;
    }

    @GetMapping
    public ResponseEntity<CartResponse> getCart() {
        return ResponseEntity.ok(cartService.getCart(SecurityUtils.getCurrentUserId()));
    }

    @PostMapping("/items")
    public ResponseEntity<CartResponse> addItem(@Valid @RequestBody CartItemRequest request) {
        return ResponseEntity.ok(cartService.addItem(SecurityUtils.getCurrentUserId(), request));
    }

    @PutMapping("/items/{productId}")
    public ResponseEntity<CartResponse> updateItem(@PathVariable Long productId,
                                                   @Valid @RequestBody UpdateCartItemRequest request) {
        return ResponseEntity.ok(cartService.updateItem(SecurityUtils.getCurrentUserId(), productId, request));
    }

    @DeleteMapping("/items/{productId}")
    public ResponseEntity<CartResponse> removeItem(@PathVariable Long productId) {
        return ResponseEntity.ok(cartService.removeItem(SecurityUtils.getCurrentUserId(), productId));
    }

    @PostMapping("/validate")
    public ResponseEntity<CartValidationResponse> validateCart() {
        return ResponseEntity.ok(cartService.validateCart(SecurityUtils.getCurrentUserId()));
    }
}
