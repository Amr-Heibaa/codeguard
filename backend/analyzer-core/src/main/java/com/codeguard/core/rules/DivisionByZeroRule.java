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
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.CharLiteralExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.IntegerLiteralExpr;
import com.github.javaparser.ast.expr.LongLiteralExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.expr.VariableDeclarationExpr;
import com.github.javaparser.resolution.types.ResolvedType;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * LOG-07 (FR-023): integer division or remainder ({@code /}, {@code %}, {@code /=}, {@code %=}) by a divisor that is always
 * zero: an integer literal, a {@code +}/{@code -}/{@code *} expression of such constants, a final field initialized with one,
 * or a local variable initialized with one and never reassigned. Values are folded from literals in the tree; submitted code
 * is never run. Floating-point division gives Infinity or NaN instead of an exception and is not reported. Exact scope:
 * docs/architecture/RULE_CATALOG.md.
 */
public final class DivisionByZeroRule implements AnalysisRule {
    public static final String ID = "LOG-07";
    /** Bounds the constant folding through named constants (a = b, b = c, ...). */
    private static final int MAX_DEPTH = 16;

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
        List<Expression> divisions = new ArrayList<>();
        for (BinaryExpr b : cu.findAll(BinaryExpr.class)) {
            if ((b.getOperator() == BinaryExpr.Operator.DIVIDE || b.getOperator() == BinaryExpr.Operator.REMAINDER)
                    && isZero(b.getRight()) && isIntegral(b)) {
                divisions.add(b);
            }
        }
        for (AssignExpr a : cu.findAll(AssignExpr.class)) {
            if ((a.getOperator() == AssignExpr.Operator.DIVIDE || a.getOperator() == AssignExpr.Operator.REMAINDER)
                    && isZero(a.getValue()) && isIntegral(a.getTarget())) {
                divisions.add(a);
            }
        }
        divisions.sort(Node.NODE_BY_BEGIN_POSITION);
        List<Defect> defects = new ArrayList<>();
        for (Expression division : divisions) {
            boolean remainder = division instanceof BinaryExpr b ? b.getOperator() == BinaryExpr.Operator.REMAINDER
                    : ((AssignExpr) division).getOperator() == AssignExpr.Operator.REMAINDER;
            Expression divisor = division instanceof BinaryExpr b ? b.getRight() : ((AssignExpr) division).getValue();
            String operation = remainder ? "Remainder" : "Division";
            defects.add(new Defect(ID + "-" + (defects.size() + 1), ID, Category.LOGIC, Severity.HIGH, Confidence.DEFINITE,
                    operation + " by zero",
                    "The divisor '" + divisor + "' is always 0, so this integer " + operation.toLowerCase()
                            + " throws ArithmeticException whenever it runs.",
                    context.fileName(), SourceLocations.of(division),
                    "Use a nonzero divisor, or check the divisor before dividing and handle the zero case."));
        }
        return List.copyOf(defects);
    }

    private static boolean isZero(Expression divisor) {
        return constant(divisor, 0, new HashSet<>()).filter(v -> v == 0).isPresent();
    }

    /** Integer value of a constant expression, or empty when it is not one this rule can fold. */
    private static Optional<Long> constant(Expression e, int depth, Set<Node> visiting) {
        e = Loops.unwrap(e);
        if (depth > MAX_DEPTH) return Optional.empty();
        try {
            if (e instanceof IntegerLiteralExpr i) return Optional.of(i.asNumber().longValue());
            if (e instanceof LongLiteralExpr l) return Optional.of(l.asNumber().longValue());
            if (e instanceof CharLiteralExpr c) return Optional.of((long) c.asChar());
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
        if (e instanceof UnaryExpr u && u.getOperator() == UnaryExpr.Operator.MINUS) {
            return constant(u.getExpression(), depth + 1, visiting).map(v -> -v);
        }
        if (e instanceof UnaryExpr u && u.getOperator() == UnaryExpr.Operator.PLUS) {
            return constant(u.getExpression(), depth + 1, visiting);
        }
        if (e instanceof BinaryExpr b && (b.getOperator() == BinaryExpr.Operator.PLUS || b.getOperator() == BinaryExpr.Operator.MINUS
                || b.getOperator() == BinaryExpr.Operator.MULTIPLY)) {
            Optional<Long> left = constant(b.getLeft(), depth + 1, visiting);
            Optional<Long> right = constant(b.getRight(), depth + 1, visiting);
            if (left.isEmpty() || right.isEmpty()) return Optional.empty();
            try {
                return Optional.of(switch (b.getOperator()) {
                    case PLUS -> Math.addExact(left.get(), right.get());
                    case MINUS -> Math.subtractExact(left.get(), right.get());
                    default -> Math.multiplyExact(left.get(), right.get());
                });
            } catch (ArithmeticException overflow) {
                return Optional.empty();
            }
        }
        if (e instanceof NameExpr name) {
            return SymbolResolver.declarationOf(name).filter(VariableDeclarator.class::isInstance).map(VariableDeclarator.class::cast)
                    .filter(v -> visiting.add(v) && neverChanges(v))
                    .flatMap(v -> v.getInitializer()).flatMap(init -> constant(init, depth + 1, visiting));
        }
        return Optional.empty();
    }

    /** A final field, or a local that is final or never written after its declaration. */
    private static boolean neverChanges(VariableDeclarator variable) {
        Optional<Node> parent = variable.getParentNode();
        if (parent.isPresent() && parent.get() instanceof FieldDeclaration field) {
            return field.isFinal() || field.getParentNode().filter(p -> p instanceof ClassOrInterfaceDeclaration c
                    && c.isInterface()).isPresent();
        }
        if (parent.isEmpty() || !(parent.get() instanceof VariableDeclarationExpr local)) {
            return false;
        }
        if (local.isFinal()) return true;
        Node scope = local;
        while (scope.getParentNode().isPresent() && !(scope instanceof BodyDeclaration<?>)) {
            scope = scope.getParentNode().get();
        }
        return Loops.writes(List.of(scope), variable, variable.getNameAsString()).filter(List::isEmpty).isPresent();
    }

    /** Integral result type; floating-point and unresolved types are not reported. */
    private static boolean isIntegral(Expression e) {
        return SymbolResolver.typeOf(e).map(DivisionByZeroRule::unboxed).filter(name -> Set.of("INT", "LONG", "SHORT", "BYTE", "CHAR")
                .contains(name)).isPresent();
    }

    private static String unboxed(ResolvedType type) {
        if (type.isPrimitive()) return type.asPrimitive().name();
        if (!type.isReferenceType()) return "";
        return switch (type.asReferenceType().getQualifiedName()) {
            case "java.lang.Integer" -> "INT";
            case "java.lang.Long" -> "LONG";
            case "java.lang.Short" -> "SHORT";
            case "java.lang.Byte" -> "BYTE";
            case "java.lang.Character" -> "CHAR";
            default -> "";
        };
    }
}
