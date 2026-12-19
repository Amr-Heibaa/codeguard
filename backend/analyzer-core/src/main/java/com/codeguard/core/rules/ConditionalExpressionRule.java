package com.codeguard.core.rules;

import com.codeguard.core.ast.SourceLocations;
import com.codeguard.core.ast.SymbolResolver;
import com.codeguard.core.compiler.CompilerDiagnosticRule;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Severity;
import com.codeguard.core.contract.SourceLocation;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.AssignExpr;
import com.github.javaparser.ast.expr.BinaryExpr;
import com.github.javaparser.ast.expr.BooleanLiteralExpr;
import com.github.javaparser.ast.expr.ConditionalExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.LiteralExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.NullLiteralExpr;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.ast.expr.StringLiteralExpr;
import com.github.javaparser.ast.expr.TextBlockLiteralExpr;
import com.github.javaparser.ast.expr.ThisExpr;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.github.javaparser.resolution.types.ResolvedType;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * LOG-01 (FR-017): incorrect conditional expressions. javac part: {@code compiler.err.incomparable.types} ({@code ==} or
 * {@code !=} between types that can never be equal). AST part, bounded: an assignment used as a condition, an {@code if} or
 * {@code ?:} whose condition is the literal {@code true} or {@code false} and has no dead branch, an operand compared with
 * itself, and a string literal compared with {@code ==} or {@code !=}. AST findings at a javac error are left to the compiler
 * rules. Exact scope: docs/architecture/RULE_CATALOG.md.
 */
public final class ConditionalExpressionRule implements AnalysisRule {
    public static final String ID = "LOG-01";

    private static final CompilerDiagnosticRule COMPILER = new CompilerDiagnosticRule(ID,
            "Compare values of compatible types, or convert one of them first.");
    private static final Set<BinaryExpr.Operator> SELF_OPERATORS = Set.of(BinaryExpr.Operator.EQUALS, BinaryExpr.Operator.NOT_EQUALS,
            BinaryExpr.Operator.LESS, BinaryExpr.Operator.LESS_EQUALS, BinaryExpr.Operator.GREATER,
            BinaryExpr.Operator.GREATER_EQUALS, BinaryExpr.Operator.AND, BinaryExpr.Operator.OR, BinaryExpr.Operator.XOR);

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
        List<Defect> defects = new ArrayList<>(COMPILER.analyze(context));
        // LOG-01 owns a javac code, so the engine runs it without an AST check: no AST, no AST findings.
        Optional<CompilationUnit> cu = context.ast().compilationUnit();
        if (cu.isPresent()) {
            List<Defect> found = new ArrayList<>();
            assignmentsAsConditions(cu.get(), context, found);
            literalConditions(cu.get(), context, found);
            selfComparisons(cu.get(), context, found);
            stringIdentity(cu.get(), context, found);
            found.stream().filter(d -> !Findings.compilerErrorWithin(context, d.location())).forEach(defects::add);
        }
        return Findings.ordered(defects);
    }

    private static void assignmentsAsConditions(CompilationUnit cu, AnalysisContext context, List<Defect> found) {
        for (Expression condition : conditions(cu)) {
            if (Loops.unwrap(condition) instanceof AssignExpr assign && assign.getOperator() == AssignExpr.Operator.ASSIGN) {
                found.add(defect(context, assign, Confidence.POTENTIAL, "Assignment used as a condition",
                        "The condition assigns '" + assign.getValue() + "' to '" + assign.getTarget() + "' instead of comparing them, so it "
                                + "is decided by the assigned value.",
                        "Use '==' to compare, or move the assignment out of the condition."));
            }
        }
    }

    /** {@code if (true)} without else and {@code true ? a : b}. An if with a branch that never runs is LOG-02. */
    private static void literalConditions(CompilationUnit cu, AnalysisContext context, List<Defect> found) {
        for (IfStmt statement : cu.findAll(IfStmt.class)) {
            if (literal(statement.getCondition()).filter(value -> value && statement.getElseStmt().isEmpty()).isPresent()) {
                found.add(defect(context, statement.getCondition(), Confidence.DEFINITE, "Condition is always true",
                        "This 'if' condition is the literal 'true', so the check does nothing.",
                        "Remove the 'if' and keep its body, or use the condition that was intended."));
            }
        }
        for (ConditionalExpr expression : cu.findAll(ConditionalExpr.class)) {
            literal(expression.getCondition()).ifPresent(value -> found.add(defect(context, expression.getCondition(),
                    Confidence.DEFINITE, "Condition is always " + value,
                    "This '?:' condition is the literal '" + value + "', so it always gives the "
                            + (value ? "first" : "second") + " value.",
                    "Use the " + (value ? "first" : "second") + " value directly, or use the condition that was intended.")));
        }
    }

    private static void selfComparisons(CompilationUnit cu, AnalysisContext context, List<Defect> found) {
        for (BinaryExpr binary : cu.findAll(BinaryExpr.class)) {
            Expression left = Loops.unwrap(binary.getLeft());
            if (!SELF_OPERATORS.contains(binary.getOperator()) || !left.equals(Loops.unwrap(binary.getRight())) || !isPlain(left)) {
                continue;
            }
            boolean logical = binary.getOperator() == BinaryExpr.Operator.AND || binary.getOperator() == BinaryExpr.Operator.OR
                    || binary.getOperator() == BinaryExpr.Operator.XOR;
            // x != x is the NaN test for floating point; skip floating and unknown types for comparisons.
            if (!logical && SymbolResolver.typeOf(left).filter(ConditionalExpressionRule::isIntegralOrReference).isEmpty()) {
                continue;
            }
            found.add(defect(context, binary, Confidence.DEFINITE, "Operand compared with itself",
                    "Both sides of '" + binary.getOperator().asString() + "' are '" + left + "', so the result never depends on its value.",
                    "Compare '" + left + "' with the value that was intended."));
        }
    }

    private static void stringIdentity(CompilationUnit cu, AnalysisContext context, List<Defect> found) {
        for (BinaryExpr binary : cu.findAll(BinaryExpr.class)) {
            if (binary.getOperator() != BinaryExpr.Operator.EQUALS && binary.getOperator() != BinaryExpr.Operator.NOT_EQUALS) {
                continue;
            }
            Expression left = Loops.unwrap(binary.getLeft());
            Expression right = Loops.unwrap(binary.getRight());
            boolean literalSide = isStringLiteral(left) || isStringLiteral(right);
            boolean nullSide = left instanceof NullLiteralExpr || right instanceof NullLiteralExpr;
            if (literalSide && !nullSide && !(isStringLiteral(left) && isStringLiteral(right))) {
                Expression other = isStringLiteral(left) ? right : left;
                Expression text = isStringLiteral(left) ? left : right;
                found.add(defect(context, binary, Confidence.POTENTIAL, "String compared with '" + binary.getOperator().asString() + "'",
                        "'" + binary.getOperator().asString() + "' checks whether both are the same object, not whether the texts are equal; "
                                + "equal strings can be different objects.",
                        "Use " + (binary.getOperator() == BinaryExpr.Operator.NOT_EQUALS ? "!" : "") + text + ".equals(" + other + ")."));
            }
        }
    }

    private static List<Expression> conditions(CompilationUnit cu) {
        List<Expression> conditions = new ArrayList<>();
        cu.findAll(IfStmt.class).forEach(s -> conditions.add(s.getCondition()));
        cu.findAll(WhileStmt.class).forEach(s -> conditions.add(s.getCondition()));
        cu.findAll(DoStmt.class).forEach(s -> conditions.add(s.getCondition()));
        cu.findAll(ForStmt.class).forEach(s -> s.getCompare().ifPresent(conditions::add));
        cu.findAll(ConditionalExpr.class).forEach(e -> conditions.add(e.getCondition()));
        return conditions;
    }

    static Optional<Boolean> literal(Expression condition) {
        return Optional.of(Loops.unwrap(condition)).filter(BooleanLiteralExpr.class::isInstance)
                .map(e -> ((BooleanLiteralExpr) e).getValue());
    }

    /** Names, literals and {@code this.x}: no calls, so comparing it with itself always gives the same result. */
    private static boolean isPlain(Expression e) {
        return e.findAll(Node.class).stream().allMatch(n -> n instanceof NameExpr || n instanceof SimpleName || n instanceof LiteralExpr
                || n instanceof FieldAccessExpr || n instanceof ThisExpr || n instanceof EnclosedExpr);
    }

    private static boolean isIntegralOrReference(ResolvedType type) {
        if (type.isPrimitive()) {
            String name = type.asPrimitive().name();
            return !name.equals("DOUBLE") && !name.equals("FLOAT");
        }
        return type.isReferenceType() && !type.asReferenceType().getQualifiedName().equals("java.lang.Double")
                && !type.asReferenceType().getQualifiedName().equals("java.lang.Float");
    }

    private static boolean isStringLiteral(Expression e) {
        return e instanceof StringLiteralExpr || e instanceof TextBlockLiteralExpr;
    }

    private static Defect defect(AnalysisContext context, Node node, Confidence confidence, String title, String description, String fix) {
        SourceLocation location = SourceLocations.of(node);
        return new Defect(ID, ID, Category.LOGIC, Severity.HIGH, confidence, title, description, context.fileName(), location, fix);
    }
}
