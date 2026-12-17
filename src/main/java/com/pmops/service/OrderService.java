package com.pmops.service;

import com.pmops.dto.CheckoutRequest;
import com.pmops.dto.OrderItemResponse;
import com.pmops.dto.OrderResponse;
import com.pmops.entity.*;
import com.pmops.exception.InsufficientInventoryException;
import com.pmops.exception.InvalidCartException;
import com.pmops.exception.ResourceNotFoundException;
import com.pmops.repository.CartRepository;
import com.pmops.repository.InventoryRepository;
import com.pmops.repository.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CartRepository cartRepository;
    private final InventoryRepository inventoryRepository;
    private final CartService cartService;
    private final AddressService addressService;

    public OrderService(OrderRepository orderRepository,
                        CartRepository cartRepository,
                        InventoryRepository inventoryRepository,
                        CartService cartService,
                        AddressService addressService) {
        this.orderRepository = orderRepository;
        this.cartRepository = cartRepository;
        this.inventoryRepository = inventoryRepository;
        this.cartService = cartService;
        this.addressService = addressService;
    }

    @Transactional
    public OrderResponse checkout(Long userId, CheckoutRequest request) {
        Cart cart = cartService.getOrCreateCart(userId);
        if (cart.getItems().isEmpty()) {
            throw new InvalidCartException("Cannot checkout with an empty cart");
        }

        // Mandatory pre-payment cart validation rule
        if (!cart.isValidated()) {
            throw new InvalidCartException("Cart validation before payment is mandatory. Please validate cart first.");
        }

        Address shippingAddress = addressService.findUserAddress(userId, request.getAddressId());

        // Re-validate product status and lock inventory rows atomically before payment & deduction
        List<Inventory> lockedInventories = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem cartItem : cart.getItems()) {
            Product product = cartItem.getProduct();
            if (!product.isEnabled()) {
                throw new InvalidCartException("Product is no longer available: " + product.getName());
            }
            if (product.getCategory() != null && !product.getCategory().isActive()) {
                throw new InvalidCartException("Product category is inactive: " + product.getName());
            }

            Inventory inventory = inventoryRepository.findByProductIdForUpdate(product.getId())
                    .orElseThrow(() -> new InsufficientInventoryException(
                            "No inventory record found for product: " + product.getName()));

            if (inventory.getQuantity() < cartItem.getQuantity()) {
                throw new InsufficientInventoryException(
                        "Insufficient inventory for product '" + product.getName()
                                + "'. Requested: " + cartItem.getQuantity()
                                + ", Available: " + inventory.getQuantity()
                );
            }

            lockedInventories.add(inventory);
            totalAmount = totalAmount.add(product.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
        }

        // Simulate payment authorization after mandatory cart & inventory validation
        String paymentReference = processPayment(request.getPaymentMethod(), totalAmount);

        // Create order and reduce inventory atomically
        Order order = new Order();
        order.setOrderNumber("ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        order.setUser(cart.getUser());
        order.setAddress(shippingAddress);
        order.setTotalAmount(totalAmount);
        order.setStatus(OrderStatus.CONFIRMED);
        order.setPaymentReference(paymentReference);

        for (int i = 0; i < cart.getItems().size(); i++) {
            CartItem cartItem = cart.getItems().get(i);
            Product product = cartItem.getProduct();
            Inventory inventory = lockedInventories.get(i);

            inventory.setQuantity(inventory.getQuantity() - cartItem.getQuantity());
            inventoryRepository.save(inventory);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setProductName(product.getName());
            orderItem.setUnitPrice(product.getPrice());
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setLineTotal(product.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity())));
            order.getItems().add(orderItem);
        }

        Order savedOrder = orderRepository.save(order);

        // Clear cart and reset validation flag
        cart.getItems().clear();
        cartService.invalidateCartValidation(cart);
        cartRepository.save(cart);

        return toResponse(savedOrder);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getUserOrders(Long userId) {
        return orderRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderResponse getUserOrderById(Long userId, Long orderId) {
        Order order = orderRepository.findByIdAndUserId(orderId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + orderId));
        return toResponse(order);
    }

    @Transactional(readOnly = true)
    public List<OrderResponse> getAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toResponse)
                .toList();
    }

    private String processPayment(String paymentMethod, BigDecimal amount) {
        return "PAY-" + paymentMethod.trim().toUpperCase() + "-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
    }

    private OrderResponse toResponse(Order order) {
        List<OrderItemResponse> itemResponses = order.getItems().stream()
                .map(item -> new OrderItemResponse(
                        item.getProduct().getId(),
                        item.getProductName(),
                        item.getUnitPrice(),
                        item.getQuantity(),
                        item.getLineTotal()
                ))
                .toList();

        return new OrderResponse(
                order.getId(),
                order.getOrderNumber(),
                order.getUser().getId(),
                order.getUser().getUsername(),
                order.getStatus(),
                order.getTotalAmount(),
                order.getPaymentReference(),
                addressService.toResponse(order.getAddress()),
                itemResponses,
                order.getCreatedAt()
        );
    }
}
