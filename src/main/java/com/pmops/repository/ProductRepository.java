package com.pmops.repository;

import com.pmops.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    boolean existsBySkuIgnoreCase(String sku);
    List<Product> findAllByEnabledTrue();
    List<Product> findByCategoryIdAndEnabledTrue(Long categoryId);
    List<Product> findByCategoryId(Long categoryId);
}
