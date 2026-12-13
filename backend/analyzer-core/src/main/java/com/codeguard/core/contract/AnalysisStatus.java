package com.codeguard.core.contract;

/**
 * Business status of one analysis (D-040), separate from HTTP status.
 * COMPLETE: every rule EXECUTED (says nothing about defect count).
 * PARTIAL: at least one rule EXECUTED and at least one SKIPPED/FAILED.
 * FAILED: no rule EXECUTED; no usable findings.
 */
public enum AnalysisStatus {
    COMPLETE, PARTIAL, FAILED;

    public static AnalysisStatus from(java.util.List<RuleStatus> ruleStatuses) {
        long executed = ruleStatuses.stream().filter(s -> s.status() == RuleExecutionStatus.EXECUTED).count();
        if (executed == 0) return FAILED;
        return executed == ruleStatuses.size() ? COMPLETE : PARTIAL;
    }
}
