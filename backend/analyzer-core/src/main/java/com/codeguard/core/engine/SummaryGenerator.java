package com.codeguard.core.engine;

import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.AnalysisStatus;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.RuleExecutionStatus;
import com.codeguard.core.contract.RuleStatus;
import com.codeguard.core.contract.Summary;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Derives totals, overall status and limitations, so they always agree with the defects and rule statuses. */
final class SummaryGenerator {
    static final String ANALYSIS_FAILURE = "ANALYSIS_FAILURE";
    /** At least one rule did not run; its reason is in {@code ruleStatuses}. */
    static final String RULES_SKIPPED = "RULES_SKIPPED";

    private SummaryGenerator() {}

    /** {@code defects} must already be aggregated; {@code stageLimitations} come from the compiler and AST stages. */
    static AnalysisResult generate(UUID analysisId, String fileName, Instant analyzedAt, long durationMs,
            List<Defect> defects, List<Limitation> stageLimitations, List<RuleStatus> statuses) {
        List<Limitation> limitations = new ArrayList<>(stageLimitations);
        String failed = ids(statuses, RuleExecutionStatus.FAILED);
        if (!failed.isEmpty()) {
            limitations.add(new Limitation(ANALYSIS_FAILURE, "Rules that failed and reported nothing: " + failed));
        }
        String skipped = ids(statuses, RuleExecutionStatus.SKIPPED);
        if (!skipped.isEmpty()) {
            limitations.add(new Limitation(RULES_SKIPPED, "Rules that did not run: " + skipped));
        }
        return new AnalysisResult(analysisId, fileName, AnalysisStatus.from(statuses), analyzedAt, durationMs,
                Summary.of(defects), defects, limitations, statuses);
    }

    private static String ids(List<RuleStatus> statuses, RuleExecutionStatus status) {
        return statuses.stream().filter(s -> s.status() == status).map(RuleStatus::ruleId).collect(Collectors.joining(", "));
    }
}
