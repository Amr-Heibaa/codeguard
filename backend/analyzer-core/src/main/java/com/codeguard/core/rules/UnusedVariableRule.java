package com.codeguard.core.rules;

import com.codeguard.core.ast.SourceLocations;
import com.codeguard.core.ast.SymbolResolver;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.codeguard.core.contract.SourceLocation;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.TryStmt;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * VAR-01 (FR-012): local variables that are declared but never read, matched by symbol identity
 * through {@link SymbolResolver}, so scopes and shadowing are honored. One rule covers both official
 * "unused variable" checklist entries.
 *
 * <p>Supported scope: local declarations (including {@code for} and for-each variables). A plain
 * assignment {@code x = ...} is a write; every other use (including {@code x += 1} and {@code x++})
 * counts as a read. Not claimed: fields and parameters (they may be used outside the file or required
 * by a signature) and try-with-resources variables (read implicitly by {@code close()}). When any use
 * of a same-named variable cannot be resolved, the candidate is skipped rather than guessed.
 */
public final class UnusedVariableRule implements AnalysisRule {
    public static final String ID = "VAR-01";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Category category() {
        return Category.VARIABLE;
    }

    @Override
    public List<Defect> analyze(AnalysisContext context) {
        CompilationUnit cu = context.ast().compilationUnit()
                .orElseThrow(() -> new RuleSkippedException("Source could not be parsed"));

        Map<VariableDeclarator, Usage> locals = new IdentityHashMap<>();
        for (VariableDeclarationExpr declaration : cu.findAll(VariableDeclarationExpr.class)) {
            if (!isTryResource(declaration)) {
                declaration.getVariables().forEach(v -> locals.put(v, new Usage()));
            }
        }
        if (locals.isEmpty()) {
            return List.of();
        }

        for (NameExpr use : cu.findAll(NameExpr.class)) {
            String name = use.getNameAsString();
            Optional<Node> declaration = SymbolResolver.declarationOf(use);
            if (declaration.isEmpty()) {
                // Unknown symbol: never guess, so no same-named local is reported.
                locals.forEach((v, usage) -> usage.uncertain |= v.getNameAsString().equals(name));
                continue;
            }
            Usage usage = locals.get(declaration.get());
            if (usage == null) {
                continue;
            }
            if (isPlainAssignmentTarget(use)) {
                usage.written = true;
            } else {
                usage.read = true;
            }
        }

        List<VariableDeclarator> unused = new ArrayList<>();
        locals.forEach((v, usage) -> {
            if (!usage.read && !usage.uncertain && SourceLocations.of(v.getName()) != null) {
                unused.add(v);
            }
        });
        unused.sort(Comparator.comparing((VariableDeclarator v) -> SourceLocations.of(v.getName()).startLine())
                .thenComparing(v -> SourceLocations.of(v.getName()).startColumn()));

        List<Defect> defects = new ArrayList<>();
        for (VariableDeclarator v : unused) {
            defects.add(defect(context.fileName(), v, locals.get(v).written, defects.size() + 1));
        }
        return List.copyOf(defects);
    }

    private static Defect defect(String fileName, VariableDeclarator variable, boolean writeOnly, int ordinal) {
        String name = variable.getNameAsString();
        SourceLocation location = SourceLocations.of(variable.getName());
        String description = writeOnly
                ? "Local variable '" + name + "' is assigned but never read, so its value is never used."
                : "Local variable '" + name + "' is declared but never used.";
        String fix = writeOnly
                ? "Remove '" + name + "' and its assignments, or read its value where it is needed. Keep any assigned expression that has side effects."
                : "Remove the declaration of '" + name + "', or use it. Keep the initializer as a statement if it has side effects.";
        // Provisional ID: the engine (CG-18) renumbers all defects as defect-<n> after sorting.
        return new Defect(ID + "-" + ordinal, ID, Category.VARIABLE, Severity.LOW, Confidence.DEFINITE,
                "Unused variable '" + name + "'", description, fileName, location, fix);
    }

    private static boolean isTryResource(VariableDeclarationExpr declaration) {
        return declaration.getParentNode()
                .filter(TryStmt.class::isInstance)
                .map(TryStmt.class::cast)
                .map(t -> t.getResources().stream().anyMatch(r -> r == declaration))
                .orElse(false);
    }

    private static boolean isPlainAssignmentTarget(NameExpr use) {
        return use.getParentNode()
                .filter(AssignExpr.class::isInstance)
                .map(AssignExpr.class::cast)
                .map(a -> a.getOperator() == AssignExpr.Operator.ASSIGN && a.getTarget() == use)
                .orElse(false);
    }

    private static final class Usage {
        boolean read;
        boolean written;
        boolean uncertain;
    }
}
