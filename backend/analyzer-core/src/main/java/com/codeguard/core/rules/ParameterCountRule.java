package com.codeguard.core.rules;

import com.codeguard.core.ast.SourceLocations;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.CallableDeclaration;
import java.util.ArrayList;
import java.util.List;

/**
 * QUAL-06 (FR-029): methods and constructors declaring more than {@value #MAX_PARAMETERS} formal parameters.
 * Measurement semantics: docs/architecture/RULE_CATALOG.md.
 */
public final class ParameterCountRule implements AnalysisRule {
    public static final String ID = "QUAL-06";
    static final int MAX_PARAMETERS = 5;

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Category category() {
        return Category.QUALITY;
    }

    @Override
    public List<Defect> analyze(AnalysisContext context) {
        CompilationUnit cu = context.ast().compilationUnit()
                .orElseThrow(() -> new RuleSkippedException("Source could not be parsed"));
        List<CallableDeclaration<?>> callables = new ArrayList<>();
        cu.findAll(CallableDeclaration.class).forEach(callables::add);
        callables.sort(Node.NODE_BY_BEGIN_POSITION);

        List<Defect> defects = new ArrayList<>();
        for (CallableDeclaration<?> callable : callables) {
            int count = callable.getParameters().size();
            if (count > MAX_PARAMETERS) {
                String name = (callable.isConstructorDeclaration() ? "Constructor '" : "Method '")
                        + callable.getNameAsString() + "'";
                defects.add(new Defect(ID + "-" + (defects.size() + 1), ID, Category.QUALITY,
                        Severity.MEDIUM, Confidence.DEFINITE,
                        name + " has too many parameters",
                        name + " declares " + count + " parameters; the limit is " + MAX_PARAMETERS + ".",
                        context.fileName(), SourceLocations.of(callable.getName()),
                        "Group related parameters into one object, or split the work into smaller methods."));
            }
        }
        return List.copyOf(defects);
    }
}
