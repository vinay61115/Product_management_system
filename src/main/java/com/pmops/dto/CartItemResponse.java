package com.pmops.dto;

import java.math.BigDecimal;

public class CartItemResponse {
    private Long productId;
    private String productName;
    private String sku;
    private BigDecimal unitPrice;
    private Integer quantity;
    private BigDecimal lineTotal;
    private Integer availableInventory;
    private boolean productEnabled;

    public CartItemResponse(Long productId, String productName, String sku, BigDecimal unitPrice,
                            Integer quantity, BigDecimal lineTotal, Integer availableInventory,
                            boolean productEnabled) {
        this.productId = productId;
        this.productName = productName;
        this.sku = sku;
        this.unitPrice = unitPrice;
        this.quantity = quantity;
        this.lineTotal = lineTotal;
        this.availableInventory = availableInventory;
        this.productEnabled = productEnabled;
    }

    public Long getProductId() {
        return productId;
    }

    public String getProductName() {
        return productName;
    }

    public String getSku() {
        return sku;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public BigDecimal getLineTotal() {
        return lineTotal;
    }

    public Integer getAvailableInventory() {
        return availableInventory;
    }

    public boolean isProductEnabled() {
        return productEnabled;
    }
}
