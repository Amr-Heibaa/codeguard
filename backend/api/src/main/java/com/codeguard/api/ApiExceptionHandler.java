package com.codeguard.api;

import com.codeguard.core.contract.ErrorResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Puts everything the controller does not map itself into the v1 error envelope, without exception text.
 * The explicit JSON content type keeps the body even when the Accept header excludes JSON.
 */
@RestControllerAdvice
class ApiExceptionHandler {
    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> handle(Exception e) {
        // Spring's own request errors: unknown path, wrong method, wrong content type.
        if (e instanceof org.springframework.web.ErrorResponse known && known.getStatusCode().is4xxClientError()) {
            // v1 has no 415: a non-JSON body is a malformed request.
            HttpStatusCode status = e instanceof HttpMediaTypeNotSupportedException ? HttpStatus.BAD_REQUEST : known.getStatusCode();
            return ResponseEntity.status(status).contentType(MediaType.APPLICATION_JSON).body(new ErrorResponse(ErrorResponse.INVALID_REQUEST,
                    "Unsupported path, method or content type; analyses take application/json"));
        }
        // Class name only: exception messages may quote source.
        LOG.error("Request failed: {}", e.getClass().getName());
        return ResponseEntity.internalServerError().contentType(MediaType.APPLICATION_JSON)
                .body(new ErrorResponse(ErrorResponse.INTERNAL_ERROR, "The request failed unexpectedly"));
    }
}
