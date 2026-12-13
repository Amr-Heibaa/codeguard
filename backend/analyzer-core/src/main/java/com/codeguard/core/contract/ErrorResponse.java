package com.codeguard.core.contract;

import java.util.Objects;

/** Body of every non-200 response. Codes and HTTP mapping are in API_CONTRACT.md. */
public record ErrorResponse(String code, String message) {
    public static final String INVALID_REQUEST = "INVALID_REQUEST";       // 400
    public static final String SOURCE_TOO_LARGE = "SOURCE_TOO_LARGE";     // 413
    public static final String ANALYZER_BUSY = "ANALYZER_BUSY";           // 429
    public static final String INTERNAL_ERROR = "INTERNAL_ERROR";         // 500
    public static final String ANALYSIS_TIMEOUT = "ANALYSIS_TIMEOUT";     // 504

    public ErrorResponse {
        Objects.requireNonNull(code, "code");
        Objects.requireNonNull(message, "message");
    }
}
