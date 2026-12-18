package com.codeguard.core.compiler;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The javac code → rule table (API_CONTRACT "Diagnostics ownership and dedup"): each error code is
 * owned by at most one rule. Codes are javac keys ({@code Diagnostic.getCode()}), observed on JDK 21.
 * Ownership is per code, not per argument: e.g. {@code compiler.err.expected} covers every "X expected".
 */
public final class DiagnosticOwnership {
    private DiagnosticOwnership() {}

    public static final Map<String, String> TABLE = Map.ofEntries(
            // SYN-01: missing separators/braces
            Map.entry("compiler.err.expected", "SYN-01"),
            Map.entry("compiler.err.expected2", "SYN-01"),
            Map.entry("compiler.err.expected3", "SYN-01"),
            Map.entry("compiler.err.expected4", "SYN-01"),
            // SYN-02: unclosed delimiters/literals (a missing closing brace ends as premature EOF)
            Map.entry("compiler.err.premature.eof", "SYN-02"),
            Map.entry("compiler.err.unclosed.str.lit", "SYN-02"),
            Map.entry("compiler.err.unclosed.char.lit", "SYN-02"),
            Map.entry("compiler.err.unclosed.text.block", "SYN-02"),
            Map.entry("compiler.err.unclosed.comment", "SYN-02"),
            // SYN-03: invalid declarations
            Map.entry("compiler.err.invalid.meth.decl.ret.type.req", "SYN-03"),
            Map.entry("compiler.err.already.defined", "SYN-03"),
            Map.entry("compiler.err.repeated.modifier", "SYN-03"),
            Map.entry("compiler.err.illegal.combination.of.modifiers", "SYN-03"),
            Map.entry("compiler.err.restricted.type.not.allowed.here", "SYN-03"),
            Map.entry("compiler.err.varargs.must.be.last", "SYN-03"),
            // Semantic codes: owners implement them (CG-25, CG-33, CG-36); CG-16 only fixes ownership.
            Map.entry("compiler.err.cant.resolve", "VAR-02"),
            Map.entry("compiler.err.cant.resolve.location", "VAR-02"),
            Map.entry("compiler.err.var.might.not.have.been.initialized", "VAR-03"),
            Map.entry("compiler.err.prob.found.req", "VAR-04"),
            Map.entry("compiler.err.incomparable.types", "LOG-01"),
            Map.entry("compiler.err.unreachable.stmt", "LOG-02"),
            Map.entry("compiler.err.missing.ret.stmt", "LOG-05"));

    /** Missing external packages/types: limitation {@code UNRESOLVED_CONTEXT}, never a defect. */
    public static final Set<String> UNRESOLVED_CONTEXT = Set.of("compiler.err.doesnt.exist", "compiler.err.cant.access");

    /**
     * Errors javac reports only in its flow pass, which runs only when attribution had no errors. Any other
     * error therefore means the flow pass did not run.
     */
    static final Set<String> FLOW_CODES = Set.of(
            "compiler.err.unreachable.stmt", "compiler.err.missing.ret.stmt",
            "compiler.err.var.might.not.have.been.initialized", "compiler.err.var.not.initialized.in.default.constructor",
            "compiler.err.var.might.already.be.assigned", "compiler.err.var.might.be.assigned.in.loop",
            "compiler.err.unreported.exception.need.to.catch.or.throw", "compiler.err.except.never.thrown.in.try",
            "compiler.err.not.exhaustive", "compiler.err.not.exhaustive.statement");

    /** Rules whose javac codes all come from the flow pass: VAR-03, LOG-02, LOG-05. */
    public static boolean isFlowRule(String ruleId) {
        return TABLE.containsValue(ruleId) && TABLE.entrySet().stream()
                .filter(e -> e.getValue().equals(ruleId)).allMatch(e -> FLOW_CODES.contains(e.getKey()));
    }

    public static Optional<String> ownerOf(String code) {
        return Optional.ofNullable(TABLE.get(code));
    }
}
