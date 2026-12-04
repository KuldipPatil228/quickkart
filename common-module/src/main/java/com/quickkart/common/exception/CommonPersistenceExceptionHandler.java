package com.quickkart.common.exception;

import com.quickkart.common.errorResponse.ErrorResponse;
import com.quickkart.common.errorResponse.ErrorResponseBuilder;
import com.quickkart.resources.HttpCode;
import com.quickkart.resources.Message;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Shared handler for database constraint violations and database/Redis outages across services.
 */
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RestControllerAdvice
@ConditionalOnClass(DataAccessResourceFailureException.class)
public class CommonPersistenceExceptionHandler {

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrity(DataIntegrityViolationException ex,
                                                             HttpServletRequest req) {
        log.warn("Database constraint violation on {} {} reason={}",
                req.getMethod(), req.getRequestURI(), ex.getMostSpecificCause().getMessage());
        return ErrorResponseBuilder.build(HttpStatus.CONFLICT, HttpCode.CONFLICT,
                Message.CONFLICT, req, null);
    }

    @ExceptionHandler(DataAccessResourceFailureException.class)
    public ResponseEntity<ErrorResponse> handleResourceFailure(DataAccessResourceFailureException ex,
                                                               HttpServletRequest req) {
        log.error("Database or Redis resource failure on {} {}: {}",
                req.getMethod(), req.getRequestURI(), ex.getMessage(), ex);
        return ErrorResponseBuilder.build(HttpStatus.SERVICE_UNAVAILABLE, HttpCode.SERVICE_UNAVAILABLE,
                "Database or cache service is temporarily unavailable.", req, null);
    }
}
