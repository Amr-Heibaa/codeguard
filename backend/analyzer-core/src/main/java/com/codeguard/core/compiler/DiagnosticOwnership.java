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
            Map.entry("compiler.err.unreachable.stmt", "LOG-02"),
            Map.entry("compiler.err.missing.ret.stmt", "LOG-05"));

    /** Missing external packages/types: limitation {@code UNRESOLVED_CONTEXT}, never a defect. */
    public static final Set<String> UNRESOLVED_CONTEXT = Set.of("compiler.err.doesnt.exist", "compiler.err.cant.access");

    public static Optional<String> ownerOf(String code) {
        return Optional.ofNullable(TABLE.get(code));
    }
}
