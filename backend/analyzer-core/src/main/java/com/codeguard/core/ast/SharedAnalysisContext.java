package com.codeguard.core.ast;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.CompilerDiagnostic;
import java.util.List;

/** Default per-request context: the source is parsed exactly once, in {@link #of}. */
public record SharedAnalysisContext(String fileName, String sourceCode, List<CompilerDiagnostic> diagnostics, ParsedSource ast)
        implements AnalysisContext {

    public SharedAnalysisContext {
        diagnostics = List.copyOf(diagnostics);
    }

    public static SharedAnalysisContext of(String fileName, String sourceCode, List<CompilerDiagnostic> diagnostics) {
        return new SharedAnalysisContext(fileName, sourceCode, diagnostics, AstParser.parse(sourceCode));
    }
}
