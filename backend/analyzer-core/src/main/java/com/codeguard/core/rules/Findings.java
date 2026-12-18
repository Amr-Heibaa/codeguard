package com.codeguard.core.rules;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.SourceLocation;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import javax.tools.Diagnostic;

/** Helpers for rules that combine javac findings with AST findings. */
final class Findings {
    private Findings() {}

    private static final Comparator<Defect> BY_POSITION = Comparator.comparing(Defect::location,
            Comparator.nullsLast(Comparator.comparingInt(SourceLocation::startLine).thenComparingInt(SourceLocation::startColumn)));

    /** Whether {@code inner} lies within {@code outer}. */
    static boolean contains(SourceLocation outer, SourceLocation inner) {
        return outer != null && inner != null && !before(inner.startLine(), inner.startColumn(), outer.startLine(), outer.startColumn())
                && !before(outer.endLine(), outer.endColumn(), inner.endLine(), inner.endColumn());
    }

    /** Whether a javac error lies within the location, so the compiler-owned rule already covers it. */
    static boolean compilerErrorWithin(AnalysisContext context, SourceLocation location) {
        return context.diagnostics().stream().anyMatch(d -> d.kind() == Diagnostic.Kind.ERROR && contains(location, d.location()));
    }

    /** Sorts by position and numbers the provisional IDs {@code <rule>-1, -2, ...}. */
    static List<Defect> ordered(List<Defect> defects) {
        List<Defect> sorted = new ArrayList<>(defects);
        sorted.sort(BY_POSITION);
        List<Defect> result = new ArrayList<>();
        for (Defect d : sorted) {
            result.add(new Defect(d.ruleId() + "-" + (result.size() + 1), d.ruleId(), d.category(), d.severity(), d.confidence(),
                    d.title(), d.description(), d.fileName(), d.location(), d.suggestedFix()));
        }
        return List.copyOf(result);
    }

    private static boolean before(int line, int column, int otherLine, int otherColumn) {
        return line < otherLine || line == otherLine && column < otherColumn;
    }
}
