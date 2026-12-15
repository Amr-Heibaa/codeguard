package com.codeguard.core.compiler;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.CompilerDiagnostic;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleInfo;
import com.codeguard.core.contract.SourceLocation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiPredicate;
import javax.tools.Diagnostic;

/**
 * A rule that reports the javac error codes it owns in {@link DiagnosticOwnership}, one defect per
 * location (dedup key {@code ruleId + location}), with javac's message as the description. Severity,
 * confidence and title come from {@link RuleCatalog#V1}. Reusable for any compiler-owned rule ID.
 */
public final class CompilerDiagnosticRule implements AnalysisRule {
    private final RuleInfo info;
    private final String suggestedFix;
    private final BiPredicate<AnalysisContext, CompilerDiagnostic> include;

    public CompilerDiagnosticRule(String ruleId, String suggestedFix) {
        this(ruleId, suggestedFix, (context, diagnostic) -> true);
    }

    /** {@code include} drops owned diagnostics that are not this rule's finding (e.g. unresolved context). */
    public CompilerDiagnosticRule(String ruleId, String suggestedFix, BiPredicate<AnalysisContext, CompilerDiagnostic> include) {
        this.include = include;
        this.info = RuleCatalog.V1.stream().filter(r -> r.id().equals(ruleId)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown rule " + ruleId));
        this.suggestedFix = suggestedFix;
    }

    @Override
    public String id() {
        return info.id();
    }

    @Override
    public Category category() {
        return info.category();
    }

    @Override
    public List<Defect> analyze(AnalysisContext context) {
        List<Defect> defects = new ArrayList<>();
        Set<SourceLocation> seen = new HashSet<>();
        boolean nullSeen = false;
        for (CompilerDiagnostic d : context.diagnostics()) {
            if (d.kind() != Diagnostic.Kind.ERROR || !info.id().equals(DiagnosticOwnership.TABLE.get(d.code()))) {
                continue;
            }
            if (!include.test(context, d)) {
                continue;
            }
            if (d.location() == null ? nullSeen : !seen.add(d.location())) {
                continue;
            }
            nullSeen |= d.location() == null;
            defects.add(new Defect(info.id() + "-" + (defects.size() + 1), info.id(), info.category(),
                    info.defaultSeverity(), info.defaultConfidence(), info.name(), d.message(),
                    context.fileName(), d.location(), suggestedFix));
        }
        return defects;
    }
}
