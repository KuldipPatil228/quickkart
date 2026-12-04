package com.example.orderService.service;

import com.example.orderService.request.OrderRequest;
import com.example.orderService.response.OrderResponse;

import java.util.List;

/**
 * Service contract for Order lifecycle operations.
 */
public interface OrderService {

    OrderResponse placeOrder(OrderRequest req);

    List<OrderResponse> getAll();

    OrderResponse getById(Long id);

    OrderResponse cancelOrder(Long id);
}
