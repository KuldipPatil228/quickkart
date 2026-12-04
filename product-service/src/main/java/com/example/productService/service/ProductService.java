package com.example.productService.service;

import com.example.productService.request.ProductRequest;
import com.example.productService.response.ProductResponse;

import java.util.List;

/**
 * Service contract for Product CRUD operations.
 */
public interface ProductService {

    ProductResponse create(ProductRequest req);

    List<ProductResponse> getAll();

    ProductResponse getById(Long id);

    ProductResponse update(Long id, ProductRequest req);

    void delete(Long id);

    ProductResponse reserveStock(Long id, Integer quantity);

    ProductResponse releaseStock(Long id, Integer quantity);
}
