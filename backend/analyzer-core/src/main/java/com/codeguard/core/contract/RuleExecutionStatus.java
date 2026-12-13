package com.codeguard.core.contract;

/** Per-rule outcome. SKIPPED = prerequisite missing; FAILED = rule threw unexpectedly. */
public enum RuleExecutionStatus { EXECUTED, SKIPPED, FAILED }
