package com.codeguard.api;

import com.codeguard.core.contract.ErrorResponse;
import jakarta.servlet.RequestDispatcher;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Errors raised by Tomcat itself (e.g. a truncated body) also use the v1 envelope instead of Spring Boot's default. */
@RestController
class ContainerErrorController implements ErrorController {
    @RequestMapping("${server.error.path:/error}")
    ResponseEntity<ErrorResponse> error(@RequestAttribute(name = RequestDispatcher.ERROR_STATUS_CODE, required = false) Integer status) {
        int code = status == null ? 404 : status;
        return ResponseEntity.status(code).contentType(MediaType.APPLICATION_JSON).body(code >= 500
                ? new ErrorResponse(ErrorResponse.INTERNAL_ERROR, "The request failed unexpectedly")
                : new ErrorResponse(ErrorResponse.INVALID_REQUEST, "The request could not be read"));
    }
}
