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
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.SimpleName;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * QUAL-02 (FR-025): reports public classes and methods without attached Javadoc.
 * Ordinary comments do not qualify, and Javadoc content or quality is intentionally not assessed.
 * Interfaces, annotations, enums and records are outside the documented public-class scope.
 */
public final class MissingDocumentationRule implements AnalysisRule {
    public static final String ID = "QUAL-02";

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
                .filter(type -> !type.isInterface() && type.isPublic() && type.getJavadocComment().isEmpty())
                .forEach(type -> candidates.add(new Candidate(type.getName(), "class")));
        cu.findAll(MethodDeclaration.class).stream()
                .filter(method -> method.isPublic() && method.getJavadocComment().isEmpty())
                .forEach(method -> candidates.add(new Candidate(method.getName(), "method")));

        candidates.removeIf(candidate -> candidate.location() == null);
        candidates.sort(Comparator.comparing((Candidate candidate) -> candidate.location().startLine())
                .thenComparing(candidate -> candidate.location().startColumn())
                .thenComparing(Candidate::kind));

        List<Defect> defects = new ArrayList<>();
        for (Candidate candidate : candidates) {
            String name = candidate.name().asString();
            defects.add(new Defect(ID + "-" + (defects.size() + 1), ID, Category.QUALITY,
                    Severity.LOW, Confidence.DEFINITE,
                    "Missing Javadoc for public " + candidate.kind() + " '" + name + "'",
                    "Public " + candidate.kind() + " '" + name + "' has no attached Javadoc comment.",
                    context.fileName(), candidate.location(),
                    "Add a Javadoc comment immediately before the public " + candidate.kind() + " declaration."));
        }
        return List.copyOf(defects);
    }

    private record Candidate(SimpleName name, String kind) {
        SourceLocation location() {
            return SourceLocations.of(name);
        }
    }
}
