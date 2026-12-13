package com.codeguard.core.contract;

/**
 * One entry of GET /api/v1/rules. {@code checklistEntries} is how many of the 22 official
 * checklist entries the rule covers (VAR-01 covers two). {@code threshold} is null when none applies.
 */
public record RuleInfo(
        String id,
        Category category,
        String requirementId,
        String name,
        String scope,
        Severity defaultSeverity,
        Confidence defaultConfidence,
        int checklistEntries,
        String threshold,
        String limitations) {}
