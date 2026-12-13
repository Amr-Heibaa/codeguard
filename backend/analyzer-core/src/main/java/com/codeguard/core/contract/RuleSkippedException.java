package com.codeguard.core.contract;

/** Thrown by a rule whose prerequisite is unavailable; the message becomes the SKIPPED reason. */
public class RuleSkippedException extends RuntimeException {
    public RuleSkippedException(String reason) {
        super(reason);
    }
}
