package com.codeguard.core.contract;

import java.util.UUID;

/** API -> worker over stdin: one UTF-8 JSON object, then stdin is closed. */
public record WorkerRequest(int protocolVersion, UUID analysisId, String fileName, String sourceCode) {
    public static final int PROTOCOL_VERSION = 1;
}
