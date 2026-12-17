package com.pmops.service;

import com.pmops.dto.*;
import com.pmops.entity.Category;
import com.pmops.entity.Inventory;
import com.pmops.entity.Product;
import com.pmops.exception.DuplicateResourceException;
import com.pmops.exception.ResourceNotFoundException;
import com.pmops.repository.InventoryRepository;
import com.pmops.repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;
    private final CategoryService categoryService;

    public ProductService(ProductRepository productRepository,
                          InventoryRepository inventoryRepository,
                          CategoryService categoryService) {
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
        this.categoryService = categoryService;
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getEnabledProducts(Long categoryId) {
        List<Product> products;
        if (categoryId != null) {
            categoryService.findCategory(categoryId);
            products = productRepository.findByCategoryIdAndEnabledTrue(categoryId);
        } else {
            products = productRepository.findAllByEnabledTrue();
        }
        return products.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ProductResponse getEnabledProductById(Long id) {
        Product product = findProduct(id);
        if (!product.isEnabled()) {
            throw new ResourceNotFoundException("Product not found with id: " + id);
        }
        return toResponse(product);
    }

    @Transactional(readOnly = true)
    public List<ProductResponse> getAllProductsForAdmin(Long categoryId) {
        List<Product> products = (categoryId != null)
                ? productRepository.findByCategoryId(categoryId)
                : productRepository.findAll();
        return products.stream().map(this::toResponse).toList();
    }

    @Transactional
    public ProductResponse createProduct(ProductRequest request) {
        String normalizedSku = request.getSku().trim().toUpperCase();
        if (productRepository.existsBySkuIgnoreCase(normalizedSku)) {
            throw new DuplicateResourceException("Product with SKU already exists: " + normalizedSku);
        }

        Product product = new Product();
        product.setName(request.getName().trim());
        product.setSku(normalizedSku);
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());
        product.setEnabled(request.getEnabled() == null || request.getEnabled());

        if (request.getCategoryId() != null) {
            Category category = categoryService.findCategory(request.getCategoryId());
            product.setCategory(category);
        }

        Inventory inventory = new Inventory();
        inventory.setQuantity(request.getQuantity());
        product.setInventory(inventory);

        Product saved = productRepository.save(product);
        return toResponse(saved);
    }

    @Transactional
    public ProductResponse updateProduct(Long id, UpdateProductRequest request) {
        Product product = findProduct(id);
        product.setName(request.getName().trim());
        product.setDescription(request.getDescription());
        product.setPrice(request.getPrice());

        if (request.getCategoryId() != null) {
            product.setCategory(categoryService.findCategory(request.getCategoryId()));
        }
        if (request.getEnabled() != null) {
            product.setEnabled(request.getEnabled());
        }

        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse updatePrice(Long id, UpdatePriceRequest request) {
        Product product = findProduct(id);
        product.setPrice(request.getPrice());
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse updateInventory(Long id, UpdateInventoryRequest request) {
        Product product = findProduct(id);
        Inventory inventory = inventoryRepository.findByProductId(id)
                .orElseGet(() -> {
                    Inventory inv = new Inventory();
                    inv.setProduct(product);
                    return inv;
                });
        inventory.setQuantity(request.getQuantity());
        inventoryRepository.save(inventory);
        product.setInventory(inventory);
        return toResponse(product);
    }

    @Transactional
    public ProductResponse updateStatus(Long id, UpdateProductStatusRequest request) {
        Product product = findProduct(id);
        product.setEnabled(request.getEnabled());
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse assignCategory(Long id, AssignCategoryRequest request) {
        Product product = findProduct(id);
        Category category = categoryService.findCategory(request.getCategoryId());
        product.setCategory(category);
        return toResponse(productRepository.save(product));
    }

    public Product findProduct(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Product not found with id: " + id));
    }

    public ProductResponse toResponse(Product product) {
        Integer qty = product.getInventory() != null ? product.getInventory().getQuantity() : 0;
        Long categoryId = product.getCategory() != null ? product.getCategory().getId() : null;
        String categoryName = product.getCategory() != null ? product.getCategory().getName() : null;

        return new ProductResponse(
                product.getId(),
                product.getName(),
                product.getSku(),
                product.getDescription(),
                product.getPrice(),
                product.isEnabled(),
                categoryId,
                categoryName,
                qty,
                product.getCreatedAt()
        );
    }
}
