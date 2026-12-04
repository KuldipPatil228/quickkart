package com.quickkart.common.exception;

import com.quickkart.common.errorResponse.ErrorResponse;
import com.quickkart.common.filter.TraceIdFilter;
import com.quickkart.resources.HttpCode;
import com.quickkart.resources.Message;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Centralized REST exception handler across all QuickKart services.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException ex, HttpServletRequest req) {
        if (ex.getStatus().is5xxServerError()) {
            log.error("API server error on {} {} code={} message={}",
                    req.getMethod(), req.getRequestURI(), ex.getErrorCode(), ex.getMessage(), ex);
        } else {
            log.warn("API error on {} {} status={} code={} message={}",
                    req.getMethod(), req.getRequestURI(), ex.getStatus().value(), ex.getErrorCode(), ex.getMessage());
        }
        return buildErrorResponse(ex.getStatus(), ex.getErrorCode(), ex.getMessage(), req, null);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleBodyValidation(MethodArgumentNotValidException ex,
                                                              HttpServletRequest req) {
        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError error : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        log.warn("Request body validation failed on {} {} errors={}",
                req.getMethod(), req.getRequestURI(), fieldErrors);
        return buildErrorResponse(HttpStatus.BAD_REQUEST, HttpCode.VALIDATION_FAILED,
                "Request validation failed.", req, fieldErrors);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorResponse> handleMethodValidation(HandlerMethodValidationException ex,
                                                                HttpServletRequest req) {
        Map<String, String> paramErrors = new LinkedHashMap<>();
        ex.getAllValidationResults().forEach(result -> {
            String paramName = result.getMethodParameter().getParameterName();
            String key = paramName != null
                    ? paramName
                    : "param" + result.getMethodParameter().getParameterIndex();
            String msg = result.getResolvableErrors().stream()
                    .map(MessageSourceResolvable::getDefaultMessage)
                    .findFirst()
                    .orElse("Invalid value");
            paramErrors.putIfAbsent(key, msg);
        });
        log.warn("Method parameter validation failed on {} {} errors={}",
                req.getMethod(), req.getRequestURI(), paramErrors);
        return buildErrorResponse(HttpStatus.BAD_REQUEST, HttpCode.VALIDATION_FAILED,
                "Parameter validation failed.", req, paramErrors);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorResponse> handleConstraintViolation(ConstraintViolationException ex,
                                                                   HttpServletRequest req) {
        Map<String, String> violations = new LinkedHashMap<>();
        ex.getConstraintViolations().forEach(v ->
                violations.putIfAbsent(v.getPropertyPath().toString(), v.getMessage()));
        log.warn("Constraint violation on {} {} errors={}",
                req.getMethod(), req.getRequestURI(), violations);
        return buildErrorResponse(HttpStatus.BAD_REQUEST, HttpCode.VALIDATION_FAILED,
                "Constraint validation failed.", req, violations);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class
    })
    public ResponseEntity<ErrorResponse> handleBadRequest(Exception ex, HttpServletRequest req) {
        log.warn("Malformed request on {} {} reason={}",
                req.getMethod(), req.getRequestURI(), ex.getMessage());
        return buildErrorResponse(HttpStatus.BAD_REQUEST, HttpCode.BAD_REQUEST,
                Message.BAD_REQUEST, req, null);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                                  HttpServletRequest req) {
        log.warn("Unsupported HTTP method on {} {} method={}",
                req.getMethod(), req.getRequestURI(), ex.getMethod());
        return buildErrorResponse(HttpStatus.METHOD_NOT_ALLOWED, HttpCode.BAD_REQUEST,
                ex.getMessage(), req, null);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NoResourceFoundException ex, HttpServletRequest req) {
        log.warn("Endpoint not found on {} {}", req.getMethod(), req.getRequestURI());
        return buildErrorResponse(HttpStatus.NOT_FOUND, HttpCode.NOT_FOUND,
                Message.NOT_FOUND, req, null);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest req) {
        log.error("Unhandled exception on {} {}: {}",
                req.getMethod(), req.getRequestURI(), ex.getMessage(), ex);
        return buildErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR, HttpCode.INTERNAL_ERROR,
                Message.INTERNAL_ERROR, req, null);
    }

    private ResponseEntity<ErrorResponse> buildErrorResponse(HttpStatus status,
                                                             String errorCode,
                                                             String message,
                                                             HttpServletRequest req,
                                                             Map<String, String> validationErrors) {
        ErrorResponse err = ErrorResponse.builder()
                .timestamp(LocalDateTime.now())
                .status(status.value())
                .error(status.name())
                .errorCode(errorCode)
                .message(message)
                .path(req.getRequestURI())
                .traceId(MDC.get(TraceIdFilter.MDC_TRACE_ID_KEY))
                .validationErrors(validationErrors)
                .build();
        return new ResponseEntity<>(err, status);
    }
}