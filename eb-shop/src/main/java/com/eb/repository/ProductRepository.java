package com.eb.repository;

import com.eb.entity.Product;
import com.eb.entity.ProductStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByStatusOrderByProductIdAsc(ProductStatus status);
}
