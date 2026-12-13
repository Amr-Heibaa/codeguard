package com.codeguard.core.contract;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.regex.Pattern;

/** Trust-boundary validation of {@link AnalysisRequest} (D-046). Empty result means valid. */
public final class RequestValidator {
    public static final int MAX_SOURCE_BYTES = 128 * 1024;
    public static final int MAX_SOURCE_LINES = 5_000;
    private static final Pattern FILE_NAME = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]{0,99}\\.java");

    private RequestValidator() {}

    public static Optional<ErrorResponse> validate(AnalysisRequest request) {
        if (request == null || request.fileName() == null || request.sourceCode() == null) {
            return invalid("fileName and sourceCode are required");
        }
        if (!FILE_NAME.matcher(request.fileName()).matches()) {
            return invalid("fileName must be a plain Java identifier ending in .java");
        }
        String source = request.sourceCode();
        if (source.isBlank()) return invalid("sourceCode must not be empty");
        if (source.getBytes(StandardCharsets.UTF_8).length > MAX_SOURCE_BYTES) {
            return tooLarge("sourceCode exceeds 128 KiB (UTF-8)");
        }
        if (countLines(source) > MAX_SOURCE_LINES) return tooLarge("sourceCode exceeds 5,000 lines");
        return Optional.empty();
    }

    /** Lines split on CRLF, CR or LF; a single trailing terminator does not start a new line. */
    public static int countLines(String source) {
        if (source.isEmpty()) return 0;
        int lines = 1;
        for (int i = 0; i < source.length(); i++) {
            char c = source.charAt(i);
            if (c == '\n' || (c == '\r' && (i + 1 == source.length() || source.charAt(i + 1) != '\n'))) lines++;
        }
        char last = source.charAt(source.length() - 1);
        return (last == '\n' || last == '\r') ? lines - 1 : lines;
    }

    private static Optional<ErrorResponse> invalid(String message) {
        return Optional.of(new ErrorResponse(ErrorResponse.INVALID_REQUEST, message));
    }

    private static Optional<ErrorResponse> tooLarge(String message) {
        return Optional.of(new ErrorResponse(ErrorResponse.SOURCE_TOO_LARGE, message));
    }
}
