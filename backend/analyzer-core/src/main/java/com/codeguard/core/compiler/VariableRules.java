package com.codeguard.core.compiler;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.CompilerDiagnostic;
import com.codeguard.core.contract.SourceLocation;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.tools.Diagnostic;

/**
 * VAR-02..04 (FR-013..015): javac-confirmed undefined, uninitialized and incompatible-type findings.
 * VAR-02 reports only unresolved <em>variables</em>; a name that may come from a missing import
 * (UNRESOLVED_CONTEXT) is a limitation, not a defect.
 */
public final class VariableRules {
    private VariableRules() {}

    /** javac's {@code cant.resolve*} message names the symbol kind, e.g. "symbol:   variable y". */
    private static final Pattern VARIABLE_SYMBOL = Pattern.compile("symbol:\\s+variable\\s+([\\w$]+)");
    private static final Pattern IMPORT = Pattern.compile("^\\s*import\\s+(?:static\\s+)?[\\w$.]*?([\\w$]+)\\s*;", Pattern.MULTILINE);

    private static final List<AnalysisRule> ALL = List.of(
            new CompilerDiagnosticRule("VAR-02", "Declare the variable before using it, or fix the name's spelling.",
                    VariableRules::isUndefinedVariable),
            new CompilerDiagnosticRule("VAR-03", "Assign the variable a value on every path before reading it."),
            new CompilerDiagnosticRule("VAR-04", "Use a value of the declared type, change the declared type, or convert explicitly."));

    public static List<AnalysisRule> all() {
        return ALL;
    }

    /**
     * True for an unresolved variable that cannot come from missing external code. With unresolved
     * imports, a name used as a qualifier ({@code Util.count()}) or equal to an imported name may be
     * an external type or static member, so it is skipped rather than guessed.
     */
    static boolean isUndefinedVariable(AnalysisContext context, CompilerDiagnostic diagnostic) {
        Matcher symbol = VARIABLE_SYMBOL.matcher(diagnostic.message());
        if (!symbol.find()) {
            return false; // unknown class or method: not an undefined variable
        }
        if (!hasUnresolvedContext(context)) {
            return true;
        }
        return diagnostic.location() != null
                && !isQualifier(context.sourceCode(), diagnostic.location())
                && !importedNames(context.sourceCode()).contains(symbol.group(1));
    }

    private static boolean hasUnresolvedContext(AnalysisContext context) {
        return context.diagnostics().stream().anyMatch(d -> d.kind() == Diagnostic.Kind.ERROR
                && DiagnosticOwnership.UNRESOLVED_CONTEXT.contains(d.code()));
    }

    private static Set<String> importedNames(String source) {
        Set<String> names = new HashSet<>();
        Matcher m = IMPORT.matcher(source);
        while (m.find()) {
            names.add(m.group(1));
        }
        return names;
    }

    /** Whether the next non-blank character after the name is '.', i.e. the name qualifies a member. */
    private static boolean isQualifier(String source, SourceLocation location) {
        int i = offset(source, location.endLine(), location.endColumn());
        while (i >= 0 && i < source.length() && Character.isWhitespace(source.charAt(i))) {
            i++;
        }
        return i >= 0 && i < source.length() && source.charAt(i) == '.';
    }

    /** Char offset of a 1-based line/column (lines end at \n, \r or \r\n, as in CompilerAnalyzer); -1 if absent. */
    private static int offset(String source, int line, int column) {
        int current = 1;
        int i = 0;
        while (current < line && i < source.length()) {
            char c = source.charAt(i++);
            if (c == '\r' && i < source.length() && source.charAt(i) == '\n') {
                i++;
            }
            if (c == '\n' || c == '\r') {
                current++;
            }
        }
        return current == line ? i + column - 1 : -1;
    }
}
