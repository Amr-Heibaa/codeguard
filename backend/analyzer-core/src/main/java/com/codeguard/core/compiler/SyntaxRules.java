package com.codeguard.core.compiler;

import com.codeguard.core.contract.AnalysisRule;
import java.util.List;

/** SYN-01..03 (FR-009..011): javac-confirmed syntax findings only; no speculative repair. */
public final class SyntaxRules {
    private SyntaxRules() {}

    private static final List<AnalysisRule> ALL = List.of(
            new CompilerDiagnosticRule("SYN-01", "Add the separator or brace the compiler expects at this position."),
            new CompilerDiagnosticRule("SYN-02", "Close the parenthesis, bracket, brace, string, character literal or comment."),
            new CompilerDiagnosticRule("SYN-03", "Fix the declaration: valid name and return type, compatible modifiers, each name declared once."));

    public static List<AnalysisRule> all() {
        return ALL;
    }
}
