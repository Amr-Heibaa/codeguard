package com.codeguard.core.rules;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.ast.SourceLocations;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.DoubleLiteralExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.IntegerLiteralExpr;
import com.github.javaparser.ast.expr.LongLiteralExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.ExpressionStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * LOG-06 (FR-022): a counter that moves away from its bound. The condition compares a local variable or parameter with
 * {@code <}, {@code <=}, {@code >} or {@code >=}; the loop changes it exactly once per iteration by a constant step (in the
 * {@code for} update or as a top-level statement of the body), and the step goes the wrong way, as in
 * {@code for (int i = 0; i < n; i--)}. Exact scope: docs/architecture/RULE_CATALOG.md.
 */
public final class LoopConditionRule implements AnalysisRule {
    public static final String ID = "LOG-06";

    /** A counter in a condition: its name, its declaration and whether the loop needs it to grow. */
    private record Counter(NameExpr name, Node declaration, boolean mustGrow, Expression bound) {}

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
            Optional<Expression> condition = Loops.condition(loop).map(Loops::unwrap);
            if (condition.isEmpty() || !(condition.get() instanceof BinaryExpr comparison)) {
                continue;
            }
            for (Counter counter : counters(comparison)) {
                Optional<Integer> step = singleStep(loop, counter);
                if (step.isPresent() && boundIsFixed(loop, counter.bound()) && (step.get() > 0) != counter.mustGrow()) {
                    defects.add(defect(context.fileName(), comparison, counter, defects.size() + 1));
                }
            }
        }
        return List.copyOf(defects);
    }

    private static List<Counter> counters(BinaryExpr comparison) {
        boolean growLeft;
        switch (comparison.getOperator()) {
            case LESS, LESS_EQUALS -> growLeft = true;
            case GREATER, GREATER_EQUALS -> growLeft = false;
            default -> {
                return List.of();
            }
        }
        List<Counter> counters = new ArrayList<>();
        Expression left = Loops.unwrap(comparison.getLeft());
        Expression right = Loops.unwrap(comparison.getRight());
        if (left instanceof NameExpr name) {
            Loops.localDeclaration(name).ifPresent(d -> counters.add(new Counter(name, d, growLeft, right)));
        }
        if (right instanceof NameExpr name) {
            Loops.localDeclaration(name).ifPresent(d -> counters.add(new Counter(name, d, !growLeft, left)));
        }
        return counters;
    }

    /** +1 or -1 when the loop writes the counter exactly once, in a supported place and by a nonzero constant step. */
    private static Optional<Integer> singleStep(Statement loop, Counter counter) {
        Optional<List<Expression>> writes = Loops.writes(Loops.iterationParts(loop), counter.declaration(), counter.name().getNameAsString());
        if (writes.isEmpty() || writes.get().size() != 1) {
            return Optional.empty();
        }
        Expression write = writes.get().get(0);
        boolean inUpdate = loop instanceof ForStmt f && f.getUpdate().stream().anyMatch(u -> u == write);
        boolean topLevel = write.getParentNode().filter(ExpressionStmt.class::isInstance)
                .flatMap(Node::getParentNode).filter(p -> p == Loops.body(loop) && p instanceof BlockStmt).isPresent();
        return inUpdate || topLevel ? direction(write, counter.name().getNameAsString()) : Optional.empty();
    }

    private static Optional<Integer> direction(Expression write, String name) {
        if (write instanceof UnaryExpr u) {
            boolean up = u.getOperator() == UnaryExpr.Operator.PREFIX_INCREMENT || u.getOperator() == UnaryExpr.Operator.POSTFIX_INCREMENT;
            return Optional.of(up ? 1 : -1);
        }
        AssignExpr assign = (AssignExpr) write;
        Expression value = Loops.unwrap(assign.getValue());
        return switch (assign.getOperator()) {
            case PLUS -> sign(value);
            case MINUS -> sign(value).map(s -> -s);
            case ASSIGN -> value instanceof BinaryExpr b ? selfStep(b, name) : Optional.empty();
            default -> Optional.empty();
        };
    }

    /** {@code i = i + c}, {@code i = c + i} and {@code i = i - c}. */
    private static Optional<Integer> selfStep(BinaryExpr value, String name) {
        Expression left = Loops.unwrap(value.getLeft());
        Expression right = Loops.unwrap(value.getRight());
        boolean leftIsSelf = left instanceof NameExpr n && n.getNameAsString().equals(name);
        boolean rightIsSelf = right instanceof NameExpr n && n.getNameAsString().equals(name);
        if (value.getOperator() == BinaryExpr.Operator.PLUS) {
            return leftIsSelf ? sign(right) : rightIsSelf ? sign(left) : Optional.empty();
        }
        return value.getOperator() == BinaryExpr.Operator.MINUS && leftIsSelf ? sign(right).map(s -> -s) : Optional.empty();
    }

    /** Sign of a numeric literal, possibly negated; empty for zero or anything that is not a literal. */
    private static Optional<Integer> sign(Expression e) {
        e = Loops.unwrap(e);
        if (e instanceof UnaryExpr u && (u.getOperator() == UnaryExpr.Operator.MINUS || u.getOperator() == UnaryExpr.Operator.PLUS)) {
            int factor = u.getOperator() == UnaryExpr.Operator.MINUS ? -1 : 1;
            return sign(u.getExpression()).map(s -> s * factor);
        }
        double value;
        try {
            if (e instanceof IntegerLiteralExpr i) value = i.asNumber().doubleValue();
            else if (e instanceof LongLiteralExpr l) value = l.asNumber().doubleValue();
            else if (e instanceof DoubleLiteralExpr d) value = d.asDouble();
            else return Optional.empty();
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
        return value == 0 ? Optional.empty() : Optional.of(value > 0 ? 1 : -1);
    }

    /** The bound must not be a local that the loop changes too; fields and method calls are accepted as they are. */
    private static boolean boundIsFixed(Statement loop, Expression bound) {
        for (NameExpr name : bound.findAll(NameExpr.class)) {
            Optional<Node> declaration = Loops.localDeclaration(name);
            if (declaration.isEmpty()) {
                continue;
            }
            Optional<List<Expression>> writes = Loops.writes(Loops.iterationParts(loop), declaration.get(), name.getNameAsString());
            if (writes.isEmpty() || !writes.get().isEmpty()) {
                return false;
            }
        }
        return true;
    }

    private static Defect defect(String fileName, BinaryExpr comparison, Counter counter, int ordinal) {
        String name = counter.name().getNameAsString();
        String description = counter.mustGrow()
                ? "The loop continues while '" + name + "' stays below its bound, but every iteration decreases '" + name + "'."
                : "The loop continues while '" + name + "' stays above its bound, but every iteration increases '" + name + "'.";
        description += " The counter moves away from the bound, so the loop either does not run at all or does not end normally.";
        String fix = counter.mustGrow()
                ? "Increase '" + name + "' on each iteration (for example '" + name + "++'), or reverse the comparison."
                : "Decrease '" + name + "' on each iteration (for example '" + name + "--'), or reverse the comparison.";
        return new Defect(ID + "-" + ordinal, ID, Category.LOGIC, Severity.HIGH, Confidence.POTENTIAL,
                "Loop counter '" + name + "' moves away from its bound", description, fileName, SourceLocations.of(comparison), fix);
    }
}
