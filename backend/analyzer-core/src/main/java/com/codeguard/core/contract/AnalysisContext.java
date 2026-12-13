package com.codeguard.core.contract;

import com.codeguard.core.ast.ParsedSource;
import java.util.List;

/**
 * Read-only per-request state shared by all rules: source, compiler diagnostics and (from CG-23)
 * the single shared AST. Rules must not mutate it or re-parse the source.
 */
public interface AnalysisContext {
    String fileName();

    String sourceCode();

    /** All javac diagnostics; each code is owned by at most one rule (see API_CONTRACT.md). */
    List<CompilerDiagnostic> diagnostics();

    /** The single shared AST and its limitations (CG-23, additive to v1). Never re-parse. */
    ParsedSource ast();
}
