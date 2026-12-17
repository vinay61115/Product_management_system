package com.pmops.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class ProductResponse {
    private Long id;
    private String name;
    private String sku;
    private String description;
    private BigDecimal price;
    private boolean enabled;
    private Long categoryId;
    private String categoryName;
    private Integer availableQuantity;
    private LocalDateTime createdAt;

    public ProductResponse(Long id, String name, String sku, String description, BigDecimal price,
                           boolean enabled, Long categoryId, String categoryName,
                           Integer availableQuantity, LocalDateTime createdAt) {
        this.id = id;
        this.name = name;
        this.sku = sku;
        this.description = description;
        this.price = price;
        this.enabled = enabled;
        this.categoryId = categoryId;
        this.categoryName = categoryName;
        this.availableQuantity = availableQuantity;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getSku() {
        return sku;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public String getCategoryName() {
        return categoryName;
    }

    public Integer getAvailableQuantity() {
        return availableQuantity;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
