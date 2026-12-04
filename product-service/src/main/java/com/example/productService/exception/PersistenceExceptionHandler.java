package com.example.productService.exception;

import com.quickkart.common.errorResponse.ErrorResponse;
import com.quickkart.common.errorResponse.ErrorResponseBuilder;
import com.quickkart.resources.HttpCode;
import com.quickkart.resources.Message;
import jakarta.persistence.EntityNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Handles JPA EntityNotFoundException; shared DB and Redis exceptions are handled by common-module.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class PersistenceExceptionHandler {

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleEntityNotFound(EntityNotFoundException ex,
                                                              HttpServletRequest req) {
        log.warn("Entity not found on {} {} message={}",
                req.getMethod(), req.getRequestURI(), ex.getMessage());
        return ErrorResponseBuilder.build(HttpStatus.NOT_FOUND, HttpCode.PRODUCT_NOT_FOUND,
                Message.NOT_FOUND, req, null);
    }
}
