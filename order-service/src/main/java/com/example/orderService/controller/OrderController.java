package com.example.orderService.controller;

import com.example.orderService.request.OrderRequest;
import com.example.orderService.response.OrderResponse;
import com.example.orderService.service.OrderService;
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
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService service;

    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(@Valid @RequestBody OrderRequest req) {
        log.info("Placing order userId={} productId={} quantity={}", req.getUserId(), req.getProductId(), req.getQuantity());
        OrderResponse created = service.placeOrder(req);
        log.info("Placed order id={} status={}", created.getId(), created.getStatus());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping
    public ResponseEntity<List<OrderResponse>> getAll() {
        List<OrderResponse> orders = service.getAll();
        log.debug("Fetched {} orders", orders.size());
        return ResponseEntity.ok(orders);
    }

    @GetMapping("/{id}")
    public ResponseEntity<OrderResponse> getById(
            @PathVariable @Positive(message = "Order id must be greater than 0") Long id) {
        OrderResponse order = service.getById(id);
        return ResponseEntity.ok(order);
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<OrderResponse> cancelOrder(
            @PathVariable @Positive(message = "Order id must be greater than 0") Long id) {
        log.info("Cancelling order id={}", id);
        OrderResponse cancelled = service.cancelOrder(id);
        log.info("Cancelled order id={} status={}", cancelled.getId(), cancelled.getStatus());
        return ResponseEntity.ok(cancelled);
    }
}
