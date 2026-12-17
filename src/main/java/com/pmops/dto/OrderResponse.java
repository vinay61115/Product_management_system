package com.pmops.dto;

import com.pmops.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class OrderResponse {
    private Long id;
    private String orderNumber;
    private Long userId;
    private String username;
    private OrderStatus status;
    private BigDecimal totalAmount;
    private String paymentReference;
    private AddressResponse shippingAddress;
    private List<OrderItemResponse> items;
    private LocalDateTime createdAt;

    public OrderResponse(Long id, String orderNumber, Long userId, String username,
                         OrderStatus status, BigDecimal totalAmount, String paymentReference,
                         AddressResponse shippingAddress, List<OrderItemResponse> items,
                         LocalDateTime createdAt) {
        this.id = id;
        this.orderNumber = orderNumber;
        this.userId = userId;
        this.username = username;
        this.status = status;
        this.totalAmount = totalAmount;
        this.paymentReference = paymentReference;
        this.shippingAddress = shippingAddress;
        this.items = items;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getOrderNumber() {
        return orderNumber;
    }

    public Long getUserId() {
        return userId;
    }

    public String getUsername() {
        return username;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public AddressResponse getShippingAddress() {
        return shippingAddress;
    }

    public List<OrderItemResponse> getItems() {
        return items;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
