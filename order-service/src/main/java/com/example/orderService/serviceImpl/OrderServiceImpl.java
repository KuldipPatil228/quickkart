package com.example.orderService.serviceImpl;

import com.example.orderService.client.DownstreamGateway;
import com.example.orderService.config.OrderCacheProperties;
import com.example.orderService.entity.Order;
import com.example.orderService.entity.OrderStatus;
import com.example.orderService.repository.OrderRepository;
import com.example.orderService.request.OrderRequest;
import com.example.orderService.response.OrderResponse;
import com.example.orderService.response.ProductSummaryResponse;
import com.example.orderService.response.UserSummaryResponse;
import com.example.orderService.service.OrderService;
import com.quickkart.common.exception.ApiException;
import com.quickkart.common.service.CommonCacheService;
import com.quickkart.resources.HttpCode;
import com.quickkart.resources.HttpStatus;
import com.quickkart.resources.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderRepository repository;
    private final DownstreamGateway downstreamGateway;
    private final CommonCacheService cacheService;
    private final OrderCacheProperties cacheProperties;

    @Override
    public OrderResponse placeOrder(OrderRequest req) {
        if (req == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, HttpCode.BAD_REQUEST, Message.BAD_REQUEST);
        }

        UserSummaryResponse user = downstreamGateway.getUserById(req.getUserId());
        if (user == null) {
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    HttpCode.SERVICE_UNAVAILABLE,
                    "user-service returned an empty response.");
        }
        if (!Boolean.TRUE.equals(user.getActive())) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    HttpCode.ACCOUNT_DISABLED,
                    Message.USER_ACCOUNT_DISABLED);
        }

        ProductSummaryResponse product = downstreamGateway.reserveStock(req.getProductId(), req.getQuantity());
        if (product == null || product.getPrice() == null) {
            releaseReservedStockSafely(req.getProductId(), req.getQuantity(), "invalid product payload");
            throw new ApiException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    HttpCode.SERVICE_UNAVAILABLE,
                    "product-service returned an incomplete product response.");
        }

        double totalAmount = BigDecimal.valueOf(product.getPrice())
                .multiply(BigDecimal.valueOf(req.getQuantity()))
                .setScale(2, RoundingMode.HALF_UP)
                .doubleValue();

        Order order = Order.builder()
                .userId(user.getId() != null ? user.getId() : req.getUserId())
                .productId(product.getId() != null ? product.getId() : req.getProductId())
                .productName(product.getName() != null ? product.getName() : "Product-" + req.getProductId())
                .quantity(req.getQuantity())
                .unitPrice(product.getPrice())
                .totalAmount(totalAmount)
                .status(OrderStatus.CREATED)
                .build();

        Order saved;
        try {
            saved = repository.save(order);
        } catch (RuntimeException ex) {
            releaseReservedStockSafely(req.getProductId(), req.getQuantity(), "order persistence failure");
            throw ex;
        }

        OrderResponse response = cacheAndRespond(saved);
        log.info("Placed order id={} userId={} productId={} quantity={} totalAmount={}",
                saved.getId(), saved.getUserId(), saved.getProductId(), saved.getQuantity(), saved.getTotalAmount());
        return response;
    }

    @Override
    public List<OrderResponse> getAll() {
        return cacheService.getOrLoadList(
                cacheProperties.getListCache(),
                cacheProperties.getListKey(),
                () -> {
                    log.debug("Fetching all orders from PostgreSQL on cache miss");
                    return repository.findAllByOrderByIdDesc().stream()
                            .map(this::toResponse)
                            .collect(Collectors.toCollection(ArrayList::new));
                });
    }

    @Override
    public OrderResponse getById(Long id) {
        validateId(id);
        return cacheService.getOrLoad(
                cacheProperties.getItemCache(),
                id,
                OrderResponse.class,
                () -> {
                    log.debug("Fetching order from PostgreSQL on cache miss id={}", id);
                    return toResponse(findOrderById(id));
                });
    }

    @Override
    public OrderResponse cancelOrder(Long id) {
        validateId(id);
        Order order = findOrderById(id);
        if (order.getStatus() == OrderStatus.CANCELLED) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    HttpCode.ORDER_ALREADY_CANCELLED,
                    Message.ORDER_ALREADY_CANCELLED + id);
        }

        downstreamGateway.releaseStock(order.getProductId(), order.getQuantity());
        order.setStatus(OrderStatus.CANCELLED);
        Order updated = repository.save(order);

        OrderResponse response = cacheAndRespond(updated);
        log.info("Cancelled order id={} productId={} releasedQuantity={}",
                updated.getId(), updated.getProductId(), updated.getQuantity());
        return response;
    }

    private void releaseReservedStockSafely(Long productId, Integer quantity, String reason) {
        try {
            downstreamGateway.releaseStock(productId, quantity);
            log.warn("Rolled back reserved stock productId={} quantity={} reason={}", productId, quantity, reason);
        } catch (RuntimeException rollbackEx) {
            log.error("CRITICAL: Failed to release reserved stock productId={} quantity={} after {}: {}",
                    productId, quantity, reason, rollbackEx.getMessage(), rollbackEx);
        }
    }

    private OrderResponse cacheAndRespond(Order order) {
        OrderResponse response = toResponse(order);
        cacheService.put(cacheProperties.getItemCache(), order.getId(), response);
        cacheService.clear(cacheProperties.getListCache());
        return response;
    }

    private Order findOrderById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        HttpCode.ORDER_NOT_FOUND,
                        Message.ORDER_NOT_FOUND + id));
    }

    private void validateId(Long id) {
        if (id == null || id <= 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, HttpCode.BAD_REQUEST, Message.BAD_REQUEST);
        }
    }

    private OrderResponse toResponse(Order order) {
        return OrderResponse.builder()
                .id(order.getId())
                .userId(order.getUserId())
                .productId(order.getProductId())
                .productName(order.getProductName())
                .quantity(order.getQuantity())
                .unitPrice(order.getUnitPrice())
                .totalAmount(order.getTotalAmount())
                .status(order.getStatus())
                .createdAt(order.getCreatedAt())
                .updatedAt(order.getUpdatedAt())
                .build();
    }
}
