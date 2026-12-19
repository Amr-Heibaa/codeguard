package com.codeguard.core.rules;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.BooleanLiteralExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.LiteralExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.stmt.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * LOG-04 (FR-020): loops that cannot end normally, in two conservative patterns. (1) The condition is missing or the literal
 * {@code true} and nothing in the loop leaves it (break, return, throw, labelled continue, yield, System.exit). (2) The
 * condition reads only local variables and parameters, none of which the loop changes, and nothing leaves it, so once
 * entered it never ends. Fields, method calls and arrays in the condition are not analysed. Exact scope:
 * docs/architecture/RULE_CATALOG.md.
 */
public final class InfiniteLoopRule implements AnalysisRule {
    public static final String ID = "LOG-04";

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
        CompilationUnit cu = context.ast().compilationUnit()
                .orElseThrow(() -> new RuleSkippedException("Source could not be parsed"));
        List<Statement> loops = new ArrayList<>(cu.findAll(Statement.class, Loops::isAnalysed));
        loops.sort(Node.NODE_BY_BEGIN_POSITION);
        List<Defect> defects = new ArrayList<>();
        for (Statement loop : loops) {
            Optional<Expression> condition = Loops.condition(loop);
            boolean alwaysTrue = condition.map(Loops::unwrap).filter(c -> c instanceof BooleanLiteralExpr b && b.getValue()).isPresent()
                    || condition.isEmpty();
            if (alwaysTrue && !Loops.canLeave(loop)) {
                defects.add(defect(context.fileName(), loop, defects.size() + 1, true));
            } else if (!alwaysTrue && conditionNeverChanges(loop, condition.get()) && !Loops.canLeave(loop)) {
                defects.add(defect(context.fileName(), loop, defects.size() + 1, false));
            }
        }
        return List.copyOf(defects);
    }

    private static boolean conditionNeverChanges(Statement loop, Expression condition) {
        if (!condition.findAll(Node.class).stream().allMatch(InfiniteLoopRule::isPlainValue)) {
            return false;
        }
        List<NameExpr> names = condition.findAll(NameExpr.class);
        if (names.isEmpty()) {
            return false; // a constant other than 'true': javac reports what it makes unreachable (LOG-02)
        }
        for (NameExpr name : names) {
            Optional<Node> declaration = Loops.localDeclaration(name);
            if (declaration.isEmpty()) {
                return false;
            }
            Optional<List<Expression>> writes = Loops.writes(Loops.iterationParts(loop), declaration.get(), name.getNameAsString());
            if (writes.isEmpty() || !writes.get().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    /** Names, literals and operators without side effects; anything else (calls, fields, arrays, ++) is not analysed. */
    private static boolean isPlainValue(Node node) {
        return node instanceof NameExpr || node instanceof SimpleName || node instanceof LiteralExpr || node instanceof BinaryExpr
                || node instanceof EnclosedExpr
                || node instanceof UnaryExpr u && !Loops.isIncrementOrDecrement(u);
    }

    private static Defect defect(String fileName, Statement loop, int ordinal, boolean alwaysTrue) {
        String keyword = Loops.keyword(loop);
        String description;
        Confidence confidence;
        if (alwaysTrue) {
            boolean calls = Loops.callsCode(loop);
            confidence = calls ? Confidence.POTENTIAL : Confidence.DEFINITE;
            description = "The condition of this '" + keyword + "' loop is always true and nothing in the loop leaves it (no break, return or throw)."
                    + (calls ? " It can only end if a called method throws." : " It never ends.");
        } else {
            confidence = Confidence.POTENTIAL;
            description = "None of the variables in the condition of this '" + keyword + "' loop changes inside the loop, and nothing in the "
                    + "loop leaves it, so once the loop starts it never ends.";
        }
        String fix = alwaysTrue
                ? "Add a break or return when the work is done, or use a condition that becomes false."
                : "Update a variable of the condition inside the loop, or add a break when the work is done.";
        return new Defect(ID + "-" + ordinal, ID, Category.LOGIC, Severity.HIGH, confidence,
                "Infinite '" + keyword + "' loop", description, fileName, Loops.keywordLocation(loop), fix);
    }
}
