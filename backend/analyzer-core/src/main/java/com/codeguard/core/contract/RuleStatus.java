package com.codeguard.core.contract;

import java.util.Objects;

/** {@code reason} is null exactly when status is EXECUTED. */
public record RuleStatus(String ruleId, RuleExecutionStatus status, String reason) {
    public RuleStatus {
        Objects.requireNonNull(ruleId, "ruleId");
        Objects.requireNonNull(status, "status");
        if ((status == RuleExecutionStatus.EXECUTED) != (reason == null)) {
            throw new IllegalArgumentException("reason must be null iff status is EXECUTED");
        }
    }
}
