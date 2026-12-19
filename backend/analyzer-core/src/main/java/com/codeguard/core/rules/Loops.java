package com.codeguard.core.rules;

import com.codeguard.core.ast.SymbolResolver;
import com.codeguard.core.contract.SourceLocation;
import com.github.javaparser.TokenRange;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.LambdaExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.SwitchExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.ast.stmt.BreakStmt;
import com.github.javaparser.ast.stmt.ContinueStmt;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ExplicitConstructorInvocationStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.LabeledStmt;
import com.github.javaparser.ast.stmt.ReturnStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.ThrowStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.github.javaparser.ast.stmt.YieldStmt;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;

/** Shared, read-only facts about {@code while}, {@code do} and {@code for} loops for LOG-04 and LOG-06. */
final class Loops {
    private Loops() {}

    /** while, do and basic for; the enhanced for always ends over a finite array and is not analysed. */
    static boolean isAnalysed(Node node) {
        return node instanceof WhileStmt || node instanceof DoStmt || node instanceof ForStmt;
    }

    /** The loop condition; empty for {@code for (;;)}. */
    static Optional<Expression> condition(Statement loop) {
        if (loop instanceof WhileStmt w) return Optional.of(w.getCondition());
        if (loop instanceof DoStmt d) return Optional.of(d.getCondition());
        return ((ForStmt) loop).getCompare();
    }

    static Statement body(Statement loop) {
        if (loop instanceof WhileStmt w) return w.getBody();
        if (loop instanceof DoStmt d) return d.getBody();
        return ((ForStmt) loop).getBody();
    }

    /** The parts that run on every iteration: the body and, for a {@code for}, its update expressions. */
    static List<Node> iterationParts(Statement loop) {
        List<Node> parts = new ArrayList<>(List.of(body(loop)));
        if (loop instanceof ForStmt f) parts.addAll(f.getUpdate());
        return parts;
    }

    static Expression unwrap(Expression e) {
        while (e instanceof EnclosedExpr enclosed) e = enclosed.getInner();
        return e;
    }

    /** True when a statement in the loop may leave it: return, throw, a break or continue that targets it or an outer statement, a yield, or System.exit. */
    static boolean canLeave(Statement loop) {
        for (Node node : ownNodes(List.of(body(loop)))) {
            if (node instanceof ReturnStmt || node instanceof ThrowStmt) return true;
            if (node instanceof YieldStmt && !hasBetween(node, loop, SwitchExpr.class)) return true;
            if (node instanceof BreakStmt b && b.getLabel().isPresent()) {
                if (!labelInside(b, b.getLabel().get().asString(), loop, false)) return true;
            } else if (node instanceof BreakStmt b && nearestBreakTarget(b) == loop) {
                return true;
            }
            if (node instanceof ContinueStmt c && c.getLabel().isPresent()
                    && !labelInside(c, c.getLabel().get().asString(), loop, true)) return true;
            if (node instanceof MethodCallExpr call && call.getNameAsString().equals("exit")
                    && call.getScope().filter(s -> s instanceof NameExpr n && n.getNameAsString().equals("System")).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /** Whether the loop calls code it cannot see (method calls, constructors), which may throw and end it. */
    static boolean callsCode(Statement loop) {
        return ownNodes(iterationParts(loop)).stream().anyMatch(n -> n instanceof MethodCallExpr || n instanceof ObjectCreationExpr
                || n instanceof ExplicitConstructorInvocationStmt);
    }

    /** Declaration of a local variable or parameter, or empty for fields and anything unresolved. */
    static Optional<Node> localDeclaration(NameExpr name) {
        return SymbolResolver.declarationOf(name).filter(d -> d instanceof Parameter
                || d instanceof VariableDeclarator v && v.getParentNode().filter(VariableDeclarationExpr.class::isInstance).isPresent());
    }

    /**
     * Assignments, {@code ++} and {@code --} of the variable inside the given parts. Empty when a write to a variable of the
     * same name cannot be resolved, so the caller skips instead of guessing.
     */
    static Optional<List<Expression>> writes(List<Node> parts, Node declaration, String name) {
        List<Expression> writes = new ArrayList<>();
        for (Node part : parts) {
            for (Expression write : part.findAll(Expression.class, Loops::isWrite)) {
                NameExpr target = (NameExpr) unwrap(write instanceof AssignExpr a ? a.getTarget() : ((UnaryExpr) write).getExpression());
                if (!target.getNameAsString().equals(name)) continue;
                Optional<Node> resolved = SymbolResolver.declarationOf(target);
                if (resolved.isEmpty()) return Optional.empty();
                if (resolved.get() == declaration) writes.add(write);
            }
        }
        return Optional.of(writes);
    }

    private static boolean isWrite(Expression e) {
        if (e instanceof AssignExpr a) return unwrap(a.getTarget()) instanceof NameExpr;
        return e instanceof UnaryExpr u && isIncrementOrDecrement(u) && unwrap(u.getExpression()) instanceof NameExpr;
    }

    static boolean isIncrementOrDecrement(UnaryExpr u) {
        return switch (u.getOperator()) {
            case PREFIX_INCREMENT, PREFIX_DECREMENT, POSTFIX_INCREMENT, POSTFIX_DECREMENT -> true;
            default -> false;
        };
    }

    /** The loop keyword only, so the editor does not highlight the whole loop. */
    static SourceLocation keywordLocation(Node node) {
        return node.getTokenRange().map(TokenRange::getBegin).flatMap(token -> token.getRange())
                .map(r -> new SourceLocation(r.begin.line, r.begin.column, r.end.line, r.end.column + 1))
                .orElse(null);
    }

    static String keyword(Statement loop) {
        return loop instanceof WhileStmt ? "while" : loop instanceof DoStmt ? "do" : "for";
    }

    /** Nodes of the parts, not entering lambdas or declarations (local and anonymous classes), whose statements cannot leave the loop. */
    private static List<Node> ownNodes(List<Node> parts) {
        List<Node> nodes = new ArrayList<>();
        Deque<Node> pending = new ArrayDeque<>(parts);
        while (!pending.isEmpty()) {
            Node node = pending.pop();
            if (node instanceof LambdaExpr || node instanceof BodyDeclaration<?>) continue;
            nodes.add(node);
            node.getChildNodes().forEach(pending::push);
        }
        return nodes;
    }

    private static boolean hasBetween(Node from, Node ancestor, Class<?> type) {
        for (Node n = from.getParentNode().orElse(null); n != null && n != ancestor; n = n.getParentNode().orElse(null)) {
            if (type.isInstance(n)) return true;
        }
        return false;
    }

    private static Node nearestBreakTarget(BreakStmt b) {
        for (Node n = b.getParentNode().orElse(null); n != null; n = n.getParentNode().orElse(null)) {
            if (n instanceof WhileStmt || n instanceof DoStmt || n instanceof ForStmt || n instanceof ForEachStmt || n instanceof SwitchStmt) {
                return n;
            }
        }
        return null;
    }

    /** Whether the label is declared inside the loop (or, with {@code onLoopCounts}, directly on it). */
    private static boolean labelInside(Statement jump, String label, Statement loop, boolean onLoopCounts) {
        for (Node n = jump.getParentNode().orElse(null); n != null && n != loop; n = n.getParentNode().orElse(null)) {
            if (n instanceof LabeledStmt l && l.getLabel().asString().equals(label)) return true;
        }
        return onLoopCounts && loop.getParentNode().filter(p -> p instanceof LabeledStmt l && l.getLabel().asString().equals(label)).isPresent();
    }
}
