package com.example.productService.serviceImpl;

import com.example.productService.config.ProductCacheProperties;
import com.example.productService.entity.Product;
import com.example.productService.repository.ProductRepository;
import com.example.productService.request.ProductRequest;
import com.example.productService.response.ProductResponse;
import com.example.productService.service.ProductService;
import com.quickkart.common.exception.ApiException;
import com.quickkart.common.service.CommonCacheService;
import com.quickkart.resources.HttpCode;
import com.quickkart.resources.HttpStatus;
import com.quickkart.resources.Message;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@EnableConfigurationProperties(ProductCacheProperties.class)
public class ProductServiceImpl implements ProductService {

    private static final int MAX_NAME_LENGTH = 150;
    private static final int MAX_DESCRIPTION_LENGTH = 1000;
    private static final int MAX_CATEGORY_LENGTH = 100;
    private static final int LOW_STOCK_THRESHOLD = 5;
    private static final Pattern VALID_CATEGORY_PATTERN = Pattern.compile("^[a-zA-Z0-9 &_-]+$");

    private final ProductRepository repository;
    private final CommonCacheService cacheService;
    private final ProductCacheProperties cacheProperties;

    @Override
    @Transactional
    public ProductResponse create(ProductRequest req) {
        validateProductRequest(req);
        String normalizedName = req.getName().trim();
        ensureUniqueName(normalizedName, null);

        Product p = new Product();
        applyRequest(p, req);
        Product saved = repository.save(p);
        logLowStockIfNeeded(saved);

        ProductResponse response = toResponse(saved);
        cacheService.put(cacheProperties.getItemCache(), saved.getId(), response);
        cacheService.clear(cacheProperties.getListCache());
        log.info("Saved product to PostgreSQL and cached id={} name={}", saved.getId(), saved.getName());
        return response;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProductResponse> getAll() {
        return cacheService.getOrLoadList(
                cacheProperties.getListCache(),
                cacheProperties.getListKey(),
                () -> {
                    log.info("Cache MISS -> querying PostgreSQL for all products");
                    List<ProductResponse> result = repository.findAll().stream()
                            .map(this::toResponse)
                            .collect(Collectors.toCollection(ArrayList::new));
                    log.debug("Fetched products from PostgreSQL count={}", result.size());
                    return result;
                }
        );
    }

    @Override
    @Transactional(readOnly = true)
    public ProductResponse getById(Long id) {
        validateId(id);
        return cacheService.getOrLoad(
                cacheProperties.getItemCache(),
                id,
                ProductResponse.class,
                () -> {
                    log.info("Cache MISS -> querying PostgreSQL for product id={}", id);
                    Product p = findProductById(id);
                    log.debug("Found product in PostgreSQL id={} name={}", p.getId(), p.getName());
                    return toResponse(p);
                }
        );
    }

    @Override
    @Transactional
    public ProductResponse update(Long id, ProductRequest req) {
        validateId(id);
        validateProductRequest(req);
        Product p = findProductById(id);
        ensureUniqueName(req.getName().trim(), id);

        applyRequest(p, req);
        Product updated = repository.save(p);
        logLowStockIfNeeded(updated);

        ProductResponse response = toResponse(updated);
        cacheService.put(cacheProperties.getItemCache(), id, response);
        cacheService.clear(cacheProperties.getListCache());
        log.info("Updated product in PostgreSQL and refreshed cache id={} name={}", updated.getId(), updated.getName());
        return response;
    }

    @Override
    @Transactional
    public void delete(Long id) {
        validateId(id);
        Product p = findProductById(id);
        repository.delete(p);
        cacheService.evict(cacheProperties.getItemCache(), id);
        cacheService.clear(cacheProperties.getListCache());
        log.info("Deleted product from PostgreSQL and evicted cache id={}", id);
    }

    @Override
    @Transactional
    public ProductResponse reserveStock(Long id, Integer quantity) {
        validateId(id);
        validateQuantity(quantity);

        Product p = findProductByIdForUpdate(id);
        int currentStock = p.getStock() != null ? p.getStock() : 0;
        if (currentStock < quantity) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    HttpCode.STOCK_LOW,
                    Message.PRODUCT_STOCK_LOW + currentStock);
        }

        p.setStock(currentStock - quantity);
        ProductResponse response = saveAndRefreshStock(p);
        log.info("Reserved stock productId={} quantity={} remainingStock={}", id, quantity, response.getStock());
        return response;
    }

    @Override
    @Transactional
    public ProductResponse releaseStock(Long id, Integer quantity) {
        validateId(id);
        validateQuantity(quantity);

        Product p = findProductByIdForUpdate(id);
        int currentStock = p.getStock() != null ? p.getStock() : 0;
        p.setStock(currentStock + quantity);
        ProductResponse response = saveAndRefreshStock(p);
        log.info("Released stock productId={} quantity={} updatedStock={}", id, quantity, response.getStock());
        return response;
    }

    private ProductResponse saveAndRefreshStock(Product p) {
        Product saved = repository.save(p);
        logLowStockIfNeeded(saved);
        ProductResponse response = toResponse(saved);
        cacheService.put(cacheProperties.getItemCache(), saved.getId(), response);
        cacheService.clear(cacheProperties.getListCache());
        return response;
    }

    private void validateQuantity(Integer quantity) {
        if (quantity == null || quantity <= 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.INVALID_STOCK,
                    "Stock quantity must be greater than 0. You provided: " + quantity);
        }
    }

    private void validateId(Long id) {
        if (id == null || id <= 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.BAD_REQUEST,
                    Message.BAD_REQUEST);
        }
    }

    private void validateProductRequest(ProductRequest req) {
        if (req == null) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.BAD_REQUEST,
                    Message.BAD_REQUEST);
        }
        validateName(req.getName());
        validateDescription(req.getDescription());
        validatePrice(req.getPrice());
        validateStock(req.getStock());
        validateCategory(req.getCategory());
    }

    private void validateName(String name) {
        if (name == null || name.isBlank()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.VALIDATION_FAILED,
                    "Product name must not be blank.");
        }
        if (name.trim().length() > MAX_NAME_LENGTH) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.VALIDATION_FAILED,
                    "Product name must not exceed " + MAX_NAME_LENGTH + " characters.");
        }
    }

    private void validateDescription(String description) {
        if (description != null && description.trim().length() > MAX_DESCRIPTION_LENGTH) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.VALIDATION_FAILED,
                    "Product description must not exceed " + MAX_DESCRIPTION_LENGTH + " characters.");
        }
    }

    private void validatePrice(Double price) {
        if (price == null || price.isNaN() || price.isInfinite() || price <= 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.INVALID_PRICE,
                    Message.PRODUCT_INVALID_PRICE + price);
        }
    }

    private void validateStock(Integer stock) {
        if (stock != null && stock < 0) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.INVALID_STOCK,
                    Message.PRODUCT_INVALID_STOCK + stock);
        }
    }

    private void validateCategory(String category) {
        if (category == null) {
            return;
        }
        String trimmed = category.trim();
        if (trimmed.isEmpty()
                || trimmed.length() > MAX_CATEGORY_LENGTH
                || !VALID_CATEGORY_PATTERN.matcher(trimmed).matches()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    HttpCode.INVALID_CATEGORY,
                    Message.PRODUCT_INVALID_CATEGORY + category);
        }
    }

    private void ensureUniqueName(String name, Long excludeId) {
        boolean exists = excludeId == null
                ? repository.existsByNameIgnoreCase(name)
                : repository.existsByNameIgnoreCaseAndIdNot(name, excludeId);
        if (exists) {
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    HttpCode.PRODUCT_ALREADY_EXISTS,
                    Message.PRODUCT_ALREADY_EXISTS + name);
        }
    }

    private Product findProductById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        HttpCode.PRODUCT_NOT_FOUND,
                        Message.PRODUCT_NOT_FOUND + id));
    }

    private Product findProductByIdForUpdate(Long id) {
        return repository.findByIdForUpdate(id)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        HttpCode.PRODUCT_NOT_FOUND,
                        Message.PRODUCT_NOT_FOUND + id));
    }

    private void logLowStockIfNeeded(Product p) {
        if (p.getStock() != null && p.getStock() <= LOW_STOCK_THRESHOLD) {
            log.warn("code={} id={} name={} msg={}{}",
                    HttpCode.STOCK_LOW, p.getId(), p.getName(), Message.PRODUCT_STOCK_LOW, p.getStock());
        }
    }

    private void applyRequest(Product p, ProductRequest req) {
        p.setName(req.getName().trim());
        p.setDescription(normalizeText(req.getDescription()));
        p.setPrice(req.getPrice());
        p.setStock(req.getStock() != null ? req.getStock() : 0);
        p.setCategory(normalizeText(req.getCategory()));
    }

    private String normalizeText(String value) {
        return value == null ? null : value.trim();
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
