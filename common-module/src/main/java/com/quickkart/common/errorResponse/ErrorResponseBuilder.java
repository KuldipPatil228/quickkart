package com.quickkart.common.errorResponse;

import com.quickkart.common.filter.TraceIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Shared factory for building consistent ErrorResponse payloads across services.
 */
public final class ErrorResponseBuilder {

    private ErrorResponseBuilder() {
    }

    public static ResponseEntity<ErrorResponse> build(HttpStatus status,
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
