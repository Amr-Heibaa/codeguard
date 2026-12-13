package com.codeguard.core.contract;

import java.util.Objects;

/** One finding. {@code location} and {@code suggestedFix} are nullable; all else is required. */
public record Defect(
        String id,
        String ruleId,
        Category category,
        Severity severity,
        Confidence confidence,
        String title,
        String description,
        String fileName,
        SourceLocation location,
        String suggestedFix) {
    public Defect {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(ruleId, "ruleId");
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(severity, "severity");
        Objects.requireNonNull(confidence, "confidence");
        Objects.requireNonNull(title, "title");
        Objects.requireNonNull(description, "description");
        Objects.requireNonNull(fileName, "fileName");
    }
}
