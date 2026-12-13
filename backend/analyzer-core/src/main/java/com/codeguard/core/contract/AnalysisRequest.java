package com.codeguard.core.contract;

/** Body of POST /api/v1/analyses. Validate with {@link RequestValidator} before use. */
public record AnalysisRequest(String fileName, String sourceCode) {}
