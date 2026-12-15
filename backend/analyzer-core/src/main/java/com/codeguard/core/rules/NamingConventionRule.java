package com.codeguard.core.rules;

import com.codeguard.core.ast.SourceLocations;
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
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.InitializerDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.SimpleName;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;

/**
 * QUAL-03 (FR-026): checks PascalCase class names, camelCase method/local-variable names and
 * UPPER_SNAKE_CASE constants.
 *
 * <p>A constant is an explicitly {@code static final} field. Constructors are not methods, and
 * methods annotated {@code @Override} are exempt because their names are constrained by another
 * declaration. Type names other than class declarations, enum constants, non-constant fields,
 * parameters, record components and pattern variables are outside this rule's supported scope.
 */
public final class NamingConventionRule implements AnalysisRule {
    public static final String ID = "QUAL-03";

    private static final Pattern PASCAL_CASE = Pattern.compile("[A-Z][A-Za-z0-9]*");
    private static final Pattern CAMEL_CASE = Pattern.compile("[a-z][A-Za-z0-9]*");
    private static final Pattern UPPER_SNAKE_CASE = Pattern.compile("[A-Z][A-Z0-9]*(?:_[A-Z0-9]+)*");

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
        List<Candidate> candidates = new ArrayList<>();

        cu.findAll(ClassOrInterfaceDeclaration.class).stream()
                .filter(type -> !type.isInterface())
                .filter(type -> !PASCAL_CASE.matcher(type.getNameAsString()).matches())
                .forEach(type -> candidates.add(new Candidate(type.getName(), "class", "PascalCase")));

        cu.findAll(MethodDeclaration.class).stream()
                .filter(method -> !isOverride(method))
                .filter(method -> !CAMEL_CASE.matcher(method.getNameAsString()).matches())
                .forEach(method -> candidates.add(new Candidate(method.getName(), "method", "camelCase")));

        cu.findAll(VariableDeclarator.class).forEach(variable -> {
            FieldDeclaration field = variable.getParentNode()
                    .filter(FieldDeclaration.class::isInstance)
                    .map(FieldDeclaration.class::cast)
                    .orElse(null);
            if (field != null) {
                if (field.isStatic() && field.isFinal()
                        && !UPPER_SNAKE_CASE.matcher(variable.getNameAsString()).matches()) {
                    candidates.add(new Candidate(variable.getName(), "constant", "UPPER_SNAKE_CASE"));
                }
            } else if (isLocal(variable) && !CAMEL_CASE.matcher(variable.getNameAsString()).matches()) {
                candidates.add(new Candidate(variable.getName(), "local variable", "camelCase"));
            }
        });

        candidates.removeIf(candidate -> candidate.location() == null);
        candidates.sort(Comparator.comparing((Candidate candidate) -> candidate.location().startLine())
                .thenComparing(candidate -> candidate.location().startColumn())
                .thenComparing(Candidate::kind));

        List<Defect> defects = new ArrayList<>();
        for (Candidate candidate : candidates) {
            String name = candidate.name().asString();
            defects.add(new Defect(ID + "-" + (defects.size() + 1), ID, Category.QUALITY,
                    Severity.LOW, Confidence.DEFINITE,
                    "Non-conforming " + candidate.kind() + " name '" + name + "'",
                    "The " + candidate.kind() + " name '" + name + "' does not use " + candidate.convention() + ".",
                    context.fileName(), candidate.location(),
                    "Rename '" + name + "' to follow " + candidate.convention() + " while updating its references."));
        }
        return List.copyOf(defects);
    }

    private static boolean isLocal(VariableDeclarator variable) {
        Node current = variable.getParentNode().orElse(null);
        while (current != null) {
            if (current instanceof MethodDeclaration
                    || current instanceof ConstructorDeclaration
                    || current instanceof InitializerDeclaration
                    || current instanceof LambdaExpr) {
                return true;
            }
            if (current instanceof TypeDeclaration<?>) {
                return false;
            }
            current = current.getParentNode().orElse(null);
        }
        return false;
    }

    private static boolean isOverride(MethodDeclaration method) {
        return method.getAnnotations().stream()
                .map(annotation -> annotation.getNameAsString())
                .anyMatch(name -> name.equals("Override") || name.endsWith(".Override"));
    }

    private record Candidate(SimpleName name, String kind, String convention) {
        SourceLocation location() {
            return SourceLocations.of(name);
        }
    }
}
