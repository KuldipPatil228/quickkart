package com.example.productService.serviceImpl;

import com.example.productService.entity.Product;
import com.example.productService.request.ProductRequest;
import com.example.productService.response.ProductResponse;
import com.quickkart.common.exception.ApiException;
import com.quickkart.resources.HttpCode;
import com.quickkart.resources.HttpStatus;
import com.quickkart.resources.Message;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;

@Slf4j
@Service
public class ProductService {

    // DB ki jagah abhi List me rakh rahe hai
    private final List<Product> products = new CopyOnWriteArrayList<>();
    private final AtomicLong idCounter = new AtomicLong(1);

    public ProductResponse create(ProductRequest req) {
        Product p = Product.builder()
                .id(idCounter.getAndIncrement())
                .name(req.getName())
                .description(req.getDescription())
                .price(req.getPrice())
                .stock(req.getStock())
                .category(req.getCategory())
                .build();

        products.add(p);
        log.debug("Stored product id={} name={}", p.getId(), p.getName());
        return toResponse(p);
    }

    public List<ProductResponse> getAll() {
        log.debug("Retrieving all products count={}", products.size());
        return products.stream().map(this::toResponse).toList();
    }

    public ProductResponse getById(Long id) {
        Product p = findProductById(id);
        log.debug("Found product id={} name={}", p.getId(), p.getName());
        return toResponse(p);
    }

    public ProductResponse update(Long id, ProductRequest req) {
        Product p = findProductById(id);
        p.setName(req.getName());
        p.setDescription(req.getDescription());
        p.setPrice(req.getPrice());
        p.setStock(req.getStock());
        p.setCategory(req.getCategory());
        log.debug("Updated stored product id={} name={}", p.getId(), p.getName());
        return toResponse(p);
    }

    public void delete(Long id) {
        Product p = findProductById(id);
        products.remove(p);
        log.debug("Removed stored product id={}", id);
    }

    private Product findProductById(Long id) {
        return products.stream()
                .filter(x -> x.getId().equals(id))
                .findFirst()
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        HttpCode.PRODUCT_NOT_FOUND,
                        Message.PRODUCT_NOT_FOUND + id));
    }

    private ProductResponse toResponse(Product p) {
        return ProductResponse.builder()
                .id(p.getId())
                .name(p.getName())
                .description(p.getDescription())
                .price(p.getPrice())
                .stock(p.getStock())
                .category(p.getCategory())
                .build();
    }
}