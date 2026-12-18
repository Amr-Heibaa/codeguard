package com.codeguard.core.rules;

import com.codeguard.core.ast.SourceLocations;
import com.codeguard.core.compiler.CompilerDiagnosticRule;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Severity;
import com.codeguard.core.contract.SourceLocation;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * LOG-02 (FR-018): dead code. javac part: {@code compiler.err.unreachable.stmt} (code after return, throw, break, continue or
 * an endless loop). AST part, bounded: the branch of an {@code if} whose condition is the literal {@code true} or
 * {@code false} that can never run, which javac deliberately accepts. Exact scope: docs/architecture/RULE_CATALOG.md.
 */
public final class DeadCodeRule implements AnalysisRule {
    public static final String ID = "LOG-02";

    private static final CompilerDiagnosticRule COMPILER = new CompilerDiagnosticRule(ID,
            "Remove the unreachable code, or move it before the statement that ends this path.");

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
        List<Defect> branches = new ArrayList<>();
        // LOG-02 owns a javac code, so the engine runs it without an AST check: no AST, no AST findings.
        Optional<CompilationUnit> cu = context.ast().compilationUnit();
        cu.ifPresent(unit -> unit.findAll(IfStmt.class).forEach(s -> deadBranch(s).ifPresent(dead -> branches.add(defect(context, s, dead)))));
        List<Defect> defects = new ArrayList<>(branches);
        // javac findings inside a dead branch are part of it.
        COMPILER.analyze(context).stream()
                .filter(d -> branches.stream().noneMatch(b -> Findings.contains(b.location(), d.location())))
                .forEach(defects::add);
        return Findings.ordered(defects);
    }

    private static Optional<Statement> deadBranch(IfStmt statement) {
        return ConditionalExpressionRule.literal(statement.getCondition())
                .flatMap(value -> value ? statement.getElseStmt() : Optional.of(statement.getThenStmt()))
                .filter(branch -> !hasNoCode(branch));
    }

    private static boolean hasNoCode(Statement statement) {
        return statement.isEmptyStmt() || statement instanceof BlockStmt block && block.getStatements().stream().allMatch(DeadCodeRule::hasNoCode);
    }

    private static Defect defect(AnalysisContext context, IfStmt statement, Statement dead) {
        boolean value = ConditionalExpressionRule.literal(statement.getCondition()).orElseThrow();
        String branch = value ? "else" : "if";
        SourceLocation location = SourceLocations.of(dead);
        return new Defect(ID, ID, Category.LOGIC, Severity.MEDIUM, Confidence.DEFINITE, "Branch that never runs",
                "The condition is the literal '" + value + "', so the '" + branch + "' branch can never run.",
                context.fileName(), location,
                "Remove the '" + branch + "' branch and the constant condition, or use the condition that was intended.");
    }
}
