package com.codeguard.core.contract;

import static com.codeguard.core.contract.Category.LOGIC;
import static com.codeguard.core.contract.Category.QUALITY;
import static com.codeguard.core.contract.Category.SYNTAX;
import static com.codeguard.core.contract.Category.VARIABLE;
import static com.codeguard.core.contract.Confidence.DEFINITE;
import static com.codeguard.core.contract.Confidence.POTENTIAL;
import static com.codeguard.core.contract.Severity.CRITICAL;
import static com.codeguard.core.contract.Severity.HIGH;
import static com.codeguard.core.contract.Severity.LOW;
import static com.codeguard.core.contract.Severity.MEDIUM;

import java.util.List;

/** Frozen v1 catalog: 21 stable rule IDs covering the 22 official checklist entries. Mirrors RULE_CATALOG.md. */
public final class RuleCatalog {
    private RuleCatalog() {}

    public static final List<RuleInfo> V1 = List.of(
            new RuleInfo("SYN-01", SYNTAX, "FR-009", "Missing semicolon or required bracket",
                    "Missing required separator or brace reported by javac; no speculative repair.",
                    CRITICAL, DEFINITE, 1, null, "Only what javac diagnostics establish."),
            new RuleInfo("SYN-02", SYNTAX, "FR-010", "Unclosed parenthesis, bracket or quote",
                    "Unclosed delimiters or literals reported by javac.",
                    CRITICAL, DEFINITE, 1, null, "Only what javac diagnostics establish."),
            new RuleInfo("SYN-03", SYNTAX, "FR-011", "Invalid variable or method declaration",
                    "Invalid declaration diagnostics reported by javac.",
                    CRITICAL, DEFINITE, 1, null, "Only what javac diagnostics establish."),
            new RuleInfo("VAR-01", VARIABLE, "FR-012", "Unused variable",
                    "Local variables declared but never read, by symbol identity.",
                    LOW, DEFINITE, 2, null, "Local scope only; fields and external use are not claimed."),
            new RuleInfo("VAR-02", VARIABLE, "FR-013", "Undefined variable",
                    "Unresolved variable confirmed by javac.",
                    CRITICAL, DEFINITE, 1, null, "Missing external dependency is a limitation, not a defect."),
            new RuleInfo("VAR-03", VARIABLE, "FR-014", "Uninitialized variable",
                    "Definite-assignment diagnostics from javac.",
                    CRITICAL, DEFINITE, 1, null, "Only where definite assignment analysis detects it."),
            new RuleInfo("VAR-04", VARIABLE, "FR-015", "Incorrect variable type",
                    "Incompatible type diagnostics from javac.",
                    CRITICAL, DEFINITE, 1, null, "Types outside the file and JDK are not resolved."),
            new RuleInfo("VAR-05", VARIABLE, "FR-016", "Unsafe type conversion",
                    "Unchecked and narrowing conversion patterns; safe widening is not reported.",
                    MEDIUM, POTENTIAL, 1, null, "Supported patterns only; runtime values are not known."),
            new RuleInfo("LOG-01", LOGIC, "FR-017", "Incorrect conditional expression",
                    "Invalid boolean conditions and a limited set of suspicious patterns.",
                    HIGH, POTENTIAL, 1, null, "Supported patterns only."),
            new RuleInfo("LOG-02", LOGIC, "FR-018", "Dead code",
                    "Unreachable-statement diagnostics and bounded constant-condition cases.",
                    MEDIUM, DEFINITE, 1, null, "Bounded static cases only."),
            new RuleInfo("LOG-03", LOGIC, "FR-019", "Empty conditional branch",
                    "Empty or comment-only if/else branches.",
                    MEDIUM, DEFINITE, 1, null, "if/else branches only."),
            new RuleInfo("LOG-04", LOGIC, "FR-020", "Infinite loop",
                    "Conservative static loop patterns with no reachable exit.",
                    HIGH, POTENTIAL, 1, null, "No general termination proof."),
            new RuleInfo("LOG-05", LOGIC, "FR-021", "Missing return statement",
                    "Missing-return diagnostics for non-void methods from javac.",
                    CRITICAL, DEFINITE, 1, null, "Only what javac diagnostics establish."),
            new RuleInfo("LOG-06", LOGIC, "FR-022", "Incorrect loop condition",
                    "Supported loop update/bound mismatches.",
                    HIGH, POTENTIAL, 1, null, "Supported patterns only; no termination proof."),
            new RuleInfo("LOG-07", LOGIC, "FR-023", "Division by zero",
                    "Integral division or remainder by a constant zero divisor.",
                    HIGH, DEFINITE, 1, null, "Floating-point division is not reported; non-constant divisors are not tracked."),
            new RuleInfo("QUAL-01", QUALITY, "FR-024", "Duplicate code block",
                    "Identical consecutive non-overlapping lexical tokens, ignoring whitespace and comments.",
                    MEDIUM, DEFINITE, 1, ">= 30 tokens", "Lexical clones only; no semantic clone claims."),
            new RuleInfo("QUAL-02", QUALITY, "FR-025", "Missing documentation",
                    "Missing Javadoc on public classes and public methods.",
                    LOW, DEFINITE, 1, null, "Checks presence only, not adequacy."),
            new RuleInfo("QUAL-03", QUALITY, "FR-026", "Poor naming convention",
                    "PascalCase types, camelCase variables and methods, UPPER_SNAKE_CASE constants.",
                    LOW, DEFINITE, 1, null, "Documented exceptions only."),
            new RuleInfo("QUAL-04", QUALITY, "FR-027", "Excessive nesting",
                    "Nested control structures; the first construct is depth 1.",
                    MEDIUM, DEFINITE, 1, "> 3 levels", "Edge semantics per D-059 fixtures."),
            new RuleInfo("QUAL-05", QUALITY, "FR-028", "Method too long",
                    "Countable method-body lines, excluding blank, comment-only and brace-only lines.",
                    MEDIUM, DEFINITE, 1, "> 50 lines", "Edge semantics per D-059 fixtures."),
            new RuleInfo("QUAL-06", QUALITY, "FR-029", "Too many parameters",
                    "Formal parameters of a method or constructor.",
                    MEDIUM, DEFINITE, 1, "> 5 parameters", "None beyond the threshold."));
}
