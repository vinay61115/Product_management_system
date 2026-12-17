package com.pmops.controller;

import com.pmops.dto.*;
import com.pmops.service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin/products")
@PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
public class AdminProductController {

    private final ProductService productService;

    public AdminProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getAllProducts(@RequestParam(required = false) Long categoryId) {
        return ResponseEntity.ok(productService.getAllProductsForAdmin(categoryId));
    }

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(@Valid @RequestBody ProductRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productService.createProduct(request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> updateProduct(@PathVariable Long id,
                                                         @Valid @RequestBody UpdateProductRequest request) {
        return ResponseEntity.ok(productService.updateProduct(id, request));
    }

    @PatchMapping("/{id}/price")
    public ResponseEntity<ProductResponse> updatePrice(@PathVariable Long id,
                                                       @Valid @RequestBody UpdatePriceRequest request) {
        return ResponseEntity.ok(productService.updatePrice(id, request));
    }

    @PutMapping("/{id}/inventory")
    public ResponseEntity<ProductResponse> updateInventory(@PathVariable Long id,
                                                           @Valid @RequestBody UpdateInventoryRequest request) {
        return ResponseEntity.ok(productService.updateInventory(id, request));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ProductResponse> updateStatus(@PathVariable Long id,
                                                        @Valid @RequestBody UpdateProductStatusRequest request) {
        return ResponseEntity.ok(productService.updateStatus(id, request));
    }

    @PatchMapping("/{id}/category")
    public ResponseEntity<ProductResponse> assignCategory(@PathVariable Long id,
                                                          @Valid @RequestBody AssignCategoryRequest request) {
        return ResponseEntity.ok(productService.assignCategory(id, request));
    }
}
