package com.codeguard.core.contract;

import java.util.List;

/**
 * One independent rule with a stable ID from {@link RuleCatalog}. Return findings (empty when none);
 * throw {@link RuleSkippedException} when a prerequisite is missing. Any other exception marks the rule FAILED.
 */
public interface AnalysisRule {
    String id();

    Category category();

    List<Defect> analyze(AnalysisContext context);
}
