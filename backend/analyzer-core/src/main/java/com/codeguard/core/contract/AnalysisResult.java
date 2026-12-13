package com.codeguard.core.contract;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Body of a 200 response to POST /api/v1/analyses and of a worker response. Immutable. */
public record AnalysisResult(
        UUID analysisId,
        String fileName,
        AnalysisStatus status,
        Instant analyzedAt,
        long durationMs,
        Summary summary,
        List<Defect> defects,
        List<Limitation> limitations,
        List<RuleStatus> ruleStatuses) {
    public AnalysisResult {
        Objects.requireNonNull(analysisId, "analysisId");
        Objects.requireNonNull(fileName, "fileName");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(analyzedAt, "analyzedAt");
        Objects.requireNonNull(summary, "summary");
        if (durationMs < 0) throw new IllegalArgumentException("durationMs must be >= 0");
        defects = List.copyOf(defects);
        limitations = List.copyOf(limitations);
        ruleStatuses = List.copyOf(ruleStatuses);
    }
}
