package com.pmops.service;

import com.pmops.dto.*;
import com.pmops.entity.*;
import com.pmops.exception.InsufficientInventoryException;
import com.pmops.exception.InvalidCartException;
import com.pmops.exception.ResourceNotFoundException;
import com.pmops.repository.CartItemRepository;
import com.pmops.repository.CartRepository;
import com.pmops.repository.InventoryRepository;
import com.pmops.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductService productService;
    private final InventoryRepository inventoryRepository;
    private final UserRepository userRepository;

    public CartService(CartRepository cartRepository,
                       CartItemRepository cartItemRepository,
                       ProductService productService,
                       InventoryRepository inventoryRepository,
                       UserRepository userRepository) {
        this.cartRepository = cartRepository;
        this.cartItemRepository = cartItemRepository;
        this.productService = productService;
        this.inventoryRepository = inventoryRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public CartResponse getCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        return toResponse(cart);
    }

    @Transactional
    public CartResponse addItem(Long userId, CartItemRequest request) {
        Cart cart = getOrCreateCart(userId);
        Product product = productService.findProduct(request.getProductId());

        if (!product.isEnabled()) {
            throw new InvalidCartException("Product is currently disabled: " + product.getName());
        }

        int availableStock = getAvailableStock(product.getId());
        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), product.getId())
                .orElse(null);

        int desiredQuantity = (item != null ? item.getQuantity() : 0) + request.getQuantity();
        if (desiredQuantity > availableStock) {
            throw new InsufficientInventoryException(
                    "Insufficient inventory for product '" + product.getName()
                            + "'. Requested: " + desiredQuantity + ", Available: " + availableStock
            );
        }

        if (item == null) {
            item = new CartItem();
            item.setCart(cart);
            item.setProduct(product);
            item.setQuantity(desiredQuantity);
            cart.getItems().add(item);
        } else {
            item.setQuantity(desiredQuantity);
        }

        invalidateCartValidation(cart);
        return toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse updateItem(Long userId, Long productId, UpdateCartItemRequest request) {
        Cart cart = getOrCreateCart(userId);
        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found in cart with id: " + productId));

        Product product = item.getProduct();
        if (!product.isEnabled()) {
            throw new InvalidCartException("Product is currently disabled: " + product.getName());
        }

        int availableStock = getAvailableStock(product.getId());
        if (request.getQuantity() > availableStock) {
            throw new InsufficientInventoryException(
                    "Insufficient inventory for product '" + product.getName()
                            + "'. Requested: " + request.getQuantity() + ", Available: " + availableStock
            );
        }

        item.setQuantity(request.getQuantity());
        invalidateCartValidation(cart);
        return toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartResponse removeItem(Long userId, Long productId) {
        Cart cart = getOrCreateCart(userId);
        CartItem item = cartItemRepository.findByCartIdAndProductId(cart.getId(), productId)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found in cart with id: " + productId));

        cart.getItems().remove(item);
        cartItemRepository.delete(item);
        invalidateCartValidation(cart);
        return toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartValidationResponse validateCart(Long userId) {
        Cart cart = getOrCreateCart(userId);
        if (cart.getItems().isEmpty()) {
            invalidateCartValidation(cart);
            cartRepository.save(cart);
            throw new InvalidCartException("Cannot validate an empty cart");
        }

        BigDecimal totalAmount = BigDecimal.ZERO;
        for (CartItem item : cart.getItems()) {
            Product product = item.getProduct();
            if (!product.isEnabled()) {
                invalidateCartValidation(cart);
                cartRepository.save(cart);
                throw new InvalidCartException("Product in cart is disabled: " + product.getName());
            }
            if (product.getCategory() != null && !product.getCategory().isActive()) {
                invalidateCartValidation(cart);
                cartRepository.save(cart);
                throw new InvalidCartException("Category for product is inactive: " + product.getName());
            }

            int availableStock = getAvailableStock(product.getId());
            if (item.getQuantity() > availableStock) {
                invalidateCartValidation(cart);
                cartRepository.save(cart);
                throw new InsufficientInventoryException(
                        "Insufficient inventory for product '" + product.getName()
                                + "'. Requested: " + item.getQuantity() + ", Available: " + availableStock
                );
            }

            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            totalAmount = totalAmount.add(lineTotal);
        }

        LocalDateTime now = LocalDateTime.now();
        cart.setValidated(true);
        cart.setValidatedAt(now);
        cartRepository.save(cart);

        return new CartValidationResponse(
                cart.getId(),
                true,
                "Cart validated successfully and ready for payment",
                totalAmount,
                now
        );
    }

    public Cart getOrCreateCart(Long userId) {
        return cartRepository.findByUserId(userId)
                .orElseGet(() -> {
                    User user = userRepository.findById(userId)
                            .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
                    Cart newCart = new Cart();
                    newCart.setUser(user);
                    return cartRepository.save(newCart);
                });
    }

    public void invalidateCartValidation(Cart cart) {
        cart.setValidated(false);
        cart.setValidatedAt(null);
    }

    private int getAvailableStock(Long productId) {
        return inventoryRepository.findByProductId(productId)
                .map(Inventory::getQuantity)
                .orElse(0);
    }

    private CartResponse toResponse(Cart cart) {
        List<CartItemResponse> itemResponses = cart.getItems().stream()
                .map(item -> {
                    Product product = item.getProduct();
                    int available = getAvailableStock(product.getId());
                    BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
                    return new CartItemResponse(
                            product.getId(),
                            product.getName(),
                            product.getSku(),
                            product.getPrice(),
                            item.getQuantity(),
                            lineTotal,
                            available,
                            product.isEnabled()
                    );
                })
                .toList();

        BigDecimal total = itemResponses.stream()
                .map(CartItemResponse::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new CartResponse(
                cart.getId(),
                cart.getUser().getId(),
                cart.isValidated(),
                cart.getValidatedAt(),
                total,
                itemResponses
        );
    }
}
