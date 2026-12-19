package com.codeguard.core.rules;

import com.codeguard.core.compiler.CompilerDiagnosticRule;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Defect;
import java.util.List;

/**
 * LOG-05 (FR-021): a method with a return type whose end can be reached without a return, as javac's flow analysis reports
 * it ({@code compiler.err.missing.ret.stmt}). javac's location is the method body. The engine skips the rule when
 * the flow pass did not run.
 */
public final class MissingReturnRule implements AnalysisRule {
    public static final String ID = "LOG-05";

    private static final CompilerDiagnosticRule COMPILER = new CompilerDiagnosticRule(ID,
            "Return a value on every path through the method, for example after the last 'if', or throw an exception.");

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Category category() {
        return Category.LOGIC;
    }

    @Override
    public List<Defect> analyze(AnalysisContext context) {
        return COMPILER.analyze(context);
    }
}
