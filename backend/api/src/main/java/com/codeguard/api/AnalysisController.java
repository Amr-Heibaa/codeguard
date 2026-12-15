package com.codeguard.api;

import com.codeguard.core.contract.AnalysisRequest;
import com.codeguard.core.contract.ErrorResponse;
import com.codeguard.core.contract.RequestValidator;
import com.codeguard.core.contract.RuleCatalogResponse;
import com.codeguard.core.contract.WorkerRequest;
import com.codeguard.core.engine.RuleRegistry;
import com.codeguard.worker.WorkerLauncher.Outcome;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The two v1 endpoints (API_CONTRACT.md). */
@RestController
@RequestMapping(path = "/api/v1", produces = MediaType.APPLICATION_JSON_VALUE)
class AnalysisController {
    /** 128 KiB of source can grow up to 6x when JSON-escaped (\\uXXXX), plus the envelope. */
    private static final int MAX_BODY_BYTES = 6 * RequestValidator.MAX_SOURCE_BYTES + 4096;

    private final WorkerManager workers;
    private final ObjectReader requests;

    AnalysisController(WorkerManager workers, ObjectMapper json) {
        this.workers = workers;
        ObjectMapper strict = json.copy();
        strict.coercionConfigFor(LogicalType.Textual)
                .setCoercion(CoercionInputShape.Integer, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Float, CoercionAction.Fail)
                .setCoercion(CoercionInputShape.Boolean, CoercionAction.Fail);
        this.requests = strict.readerFor(AnalysisRequest.class)
                .with(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    @GetMapping("/rules")
    RuleCatalogResponse rules() {
        return RuleRegistry.catalog();
    }

    /** Reads the stream itself: @RequestBody has no size cap, and Spring logs its parse errors, which quote the source. */
    @PostMapping(path = "/analyses", consumes = MediaType.APPLICATION_JSON_VALUE)
    ResponseEntity<?> analyze(InputStream in) {
        AnalysisRequest request;
        try {
            byte[] body = in.readNBytes(MAX_BODY_BYTES + 1);
            if (body.length > MAX_BODY_BYTES) {
                return error(HttpStatus.PAYLOAD_TOO_LARGE, ErrorResponse.SOURCE_TOO_LARGE, "Request body is too large");
            }
            request = requests.readValue(body);
        } catch (IOException e) { // Truncated, undecodable or not the expected JSON; the message may quote source.
            return invalid("Request body must be a JSON object with fileName and sourceCode only");
        }
        Optional<ErrorResponse> rejected = RequestValidator.validate(request);
        if (rejected.isPresent()) {
            boolean tooLarge = rejected.get().code().equals(ErrorResponse.SOURCE_TOO_LARGE);
            return ResponseEntity.status(tooLarge ? HttpStatus.PAYLOAD_TOO_LARGE : HttpStatus.BAD_REQUEST).body(rejected.get());
        }
        // An unpaired surrogate escape is legal JSON but cannot be sent to the worker as UTF-8.
        if (!StandardCharsets.UTF_8.newEncoder().canEncode(request.sourceCode())) {
            return invalid("sourceCode must be valid Unicode text");
        }

        Optional<Outcome> outcome = workers.tryRun(new WorkerRequest(
                WorkerRequest.PROTOCOL_VERSION, UUID.randomUUID(), request.fileName(), request.sourceCode()));
        if (outcome.isEmpty()) {
            return error(HttpStatus.TOO_MANY_REQUESTS, ErrorResponse.ANALYZER_BUSY, "Another analysis is running; try again shortly");
        }
        return switch (outcome.get().kind()) {
            case OK -> ResponseEntity.ok(outcome.get().result());
            case TIMEOUT -> error(HttpStatus.GATEWAY_TIMEOUT, ErrorResponse.ANALYSIS_TIMEOUT, "Analysis exceeded 10 seconds and was stopped");
            default -> error(HttpStatus.INTERNAL_SERVER_ERROR, ErrorResponse.INTERNAL_ERROR, "The analyzer failed unexpectedly");
        };
    }

    private static ResponseEntity<ErrorResponse> invalid(String message) {
        return error(HttpStatus.BAD_REQUEST, ErrorResponse.INVALID_REQUEST, message);
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, String code, String message) {
        return ResponseEntity.status(status).body(new ErrorResponse(code, message));
    }
}
