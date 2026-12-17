package com.pmops.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class CartValidationResponse {
    private Long cartId;
    private boolean valid;
    private String message;
    private BigDecimal totalAmount;
    private LocalDateTime validatedAt;

    public CartValidationResponse(Long cartId, boolean valid, String message,
                                  BigDecimal totalAmount, LocalDateTime validatedAt) {
        this.cartId = cartId;
        this.valid = valid;
        this.message = message;
        this.totalAmount = totalAmount;
        this.validatedAt = validatedAt;
    }

    public Long getCartId() {
        return cartId;
    }

    public boolean isValid() {
        return valid;
    }

    public String getMessage() {
        return message;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public LocalDateTime getValidatedAt() {
        return validatedAt;
    }
}
