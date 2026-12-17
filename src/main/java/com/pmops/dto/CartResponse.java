package com.pmops.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class CartResponse {
    private Long cartId;
    private Long userId;
    private boolean validated;
    private LocalDateTime validatedAt;
    private BigDecimal totalAmount;
    private List<CartItemResponse> items;

    public CartResponse(Long cartId, Long userId, boolean validated, LocalDateTime validatedAt,
                        BigDecimal totalAmount, List<CartItemResponse> items) {
        this.cartId = cartId;
        this.userId = userId;
        this.validated = validated;
        this.validatedAt = validatedAt;
        this.totalAmount = totalAmount;
        this.items = items;
    }

    public Long getCartId() {
        return cartId;
    }

    public Long getUserId() {
        return userId;
    }

    public boolean isValidated() {
        return validated;
    }

    public LocalDateTime getValidatedAt() {
        return validatedAt;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public List<CartItemResponse> getItems() {
        return items;
    }
}
