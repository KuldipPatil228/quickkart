package com.example.productService.controller;

import com.example.productService.request.ProductRequest;
import com.example.productService.response.ProductResponse;
import com.example.productService.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Slf4j
@Validated
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService service;

    // 1. Product Banana - POST
    // POST http://localhost:8001/api/products
    @PostMapping
    public ResponseEntity<ProductResponse> create(@Valid @RequestBody ProductRequest req) {
        log.info("Creating product name={} category={} price={}", req.getName(), req.getCategory(), req.getPrice());
        ProductResponse created = service.create(req);
        log.info("Created product id={} name={}", created.getId(), created.getName());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    // 2. Saare Product Dekhna - GET
    // GET http://localhost:8001/api/products
    @GetMapping
    public ResponseEntity<List<ProductResponse>> getAll() {
        log.info("Fetching all products");
        List<ProductResponse> products = service.getAll();
        log.info("Fetched products count={}", products.size());
        return ResponseEntity.ok(products);
    }

    // 3. Ek Product Dekhna - GET
    // GET http://localhost:8001/api/products/1
    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getById(
            @PathVariable @Positive(message = "Product id must be greater than 0") Long id) {
        log.info("Fetching product id={}", id);
        return ResponseEntity.ok(service.getById(id));
    }

    // 4. Product Update Karna - PUT
    // PUT http://localhost:8001/api/products/1
    @PutMapping("/{id}")
    public ResponseEntity<ProductResponse> update(
            @PathVariable @Positive(message = "Product id must be greater than 0") Long id,
            @Valid @RequestBody ProductRequest req) {
        log.info("Updating product id={} name={}", id, req.getName());
        ProductResponse updated = service.update(id, req);
        log.info("Updated product id={} name={}", updated.getId(), updated.getName());
        return ResponseEntity.ok(updated);
    }

    // 5. Product Delete Karna - DELETE
    // DELETE http://localhost:8001/api/products/1
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable @Positive(message = "Product id must be greater than 0") Long id) {
        log.info("Deleting product id={}", id);
        service.delete(id);
        log.info("Deleted product id={}", id);
        return ResponseEntity.noContent().build();
    }

    // 6. Stock Reserve Karna (Sync order placement) - POST
    // POST http://localhost:8001/api/products/1/reserve?quantity=2
    @PostMapping("/{id}/reserve")
    public ResponseEntity<ProductResponse> reserveStock(
            @PathVariable @Positive(message = "Product id must be greater than 0") Long id,
            @RequestParam @Positive(message = "Quantity must be greater than 0") Integer quantity) {
        log.info("Reserving stock productId={} quantity={}", id, quantity);
        ProductResponse updated = service.reserveStock(id, quantity);
        log.info("Reserved stock productId={} remainingStock={}", updated.getId(), updated.getStock());
        return ResponseEntity.ok(updated);
    }

    // 7. Stock Release Karna (Order cancel / rollback) - POST
    // POST http://localhost:8001/api/products/1/release?quantity=2
    @PostMapping("/{id}/release")
    public ResponseEntity<ProductResponse> releaseStock(
            @PathVariable @Positive(message = "Product id must be greater than 0") Long id,
            @RequestParam @Positive(message = "Quantity must be greater than 0") Integer quantity) {
        log.info("Releasing stock productId={} quantity={}", id, quantity);
        ProductResponse updated = service.releaseStock(id, quantity);
        log.info("Released stock productId={} updatedStock={}", updated.getId(), updated.getStock());
        return ResponseEntity.ok(updated);
    }
}