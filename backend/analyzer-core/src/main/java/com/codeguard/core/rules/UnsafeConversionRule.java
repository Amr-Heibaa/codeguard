package com.codeguard.core.rules;

import com.codeguard.core.ast.SourceLocations;
import com.codeguard.core.ast.SymbolResolver;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleInfo;
import com.codeguard.core.contract.RuleSkippedException;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.CastExpr;
import com.github.javaparser.ast.expr.CharLiteralExpr;
import com.github.javaparser.ast.expr.EnclosedExpr;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.IntegerLiteralExpr;
import com.github.javaparser.ast.expr.LongLiteralExpr;
import com.github.javaparser.ast.expr.UnaryExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithTypeParameters;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.type.Type;
import com.github.javaparser.ast.type.WildcardType;
import com.github.javaparser.resolution.types.ResolvedReferenceType;
import com.github.javaparser.resolution.types.ResolvedType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * VAR-05 (FR-016): explicit casts that can lose data or are not checked at run time.
 *
 * <p>Supported patterns: primitive narrowing casts (JLS 5.1.3, e.g. {@code (int) aDouble}), except a
 * constant that fits the target; and unchecked casts to a parameterized type or a type variable from a
 * source type without type arguments (e.g. {@code (List<String>) anObject}). Widening, identity and
 * checked reference casts are not reported. When the source type cannot be resolved (external or
 * undefined code), the cast is skipped, never guessed. Implicit lossy conversions do not compile and
 * belong to VAR-04 ({@code prob.found.req}), so the two rules never report the same code.
 */
public final class UnsafeConversionRule implements AnalysisRule {
    public static final String ID = "VAR-05";

    private static final RuleInfo INFO = RuleCatalog.V1.stream().filter(r -> r.id().equals(ID)).findFirst().orElseThrow();

    /** JLS 5.1.2 widening primitive conversions; any other numeric pair (not identity) is narrowing. */
    private static final Map<String, Set<String>> WIDENS_TO = Map.of(
            "byte", Set.of("short", "int", "long", "float", "double"),
            "short", Set.of("int", "long", "float", "double"),
            "char", Set.of("int", "long", "float", "double"),
            "int", Set.of("long", "float", "double"),
            "long", Set.of("float", "double"),
            "float", Set.of("double"),
            "double", Set.of());

    private static final Map<String, long[]> INTEGRAL_RANGE = Map.of(
            "byte", new long[] {Byte.MIN_VALUE, Byte.MAX_VALUE},
            "short", new long[] {Short.MIN_VALUE, Short.MAX_VALUE},
            "char", new long[] {Character.MIN_VALUE, Character.MAX_VALUE},
            "int", new long[] {Integer.MIN_VALUE, Integer.MAX_VALUE});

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
        List<Defect> defects = new ArrayList<>();
        for (CastExpr cast : cu.findAll(CastExpr.class)) {
            Optional<String> problem = cast.getType().isPrimitiveType() ? narrowing(cast) : unchecked(cast);
            problem.ifPresent(description -> defects.add(new Defect(ID + "-" + (defects.size() + 1), ID, INFO.category(),
                    INFO.defaultSeverity(), INFO.defaultConfidence(), INFO.name(), description, context.fileName(),
                    SourceLocations.of(cast), fixFor(cast))));
        }
        return defects;
    }

    private static Optional<String> narrowing(CastExpr cast) {
        String target = cast.getType().asString();
        Optional<String> source = SymbolResolver.typeOf(cast.getExpression())
                .filter(ResolvedType::isPrimitive).map(ResolvedType::describe);
        if (source.isEmpty() || !WIDENS_TO.containsKey(source.get()) || !WIDENS_TO.containsKey(target)
                || source.get().equals(target) || WIDENS_TO.get(source.get()).contains(target)
                || constantFits(cast.getExpression(), target)) {
            return Optional.empty();
        }
        return Optional.of("Narrowing cast from " + source.get() + " to " + target
                + " can lose magnitude or precision.");
    }

    private static boolean constantFits(Expression expression, String target) {
        long[] range = INTEGRAL_RANGE.get(target);
        Optional<Long> value = constant(expression);
        return range != null && value.isPresent() && value.get() >= range[0] && value.get() <= range[1];
    }

    private static Optional<Long> constant(Expression e) {
        while (e instanceof EnclosedExpr enclosed) {
            e = enclosed.getInner();
        }
        try {
            if (e instanceof IntegerLiteralExpr i) {
                return Optional.of(i.asNumber().longValue());
            }
            if (e instanceof LongLiteralExpr l) {
                return Optional.of(l.asNumber().longValue());
            }
        } catch (NumberFormatException ex) {
            return Optional.empty();
        }
        if (e instanceof CharLiteralExpr c) {
            return Optional.of((long) c.asChar());
        }
        if (e instanceof UnaryExpr u && u.getOperator() == UnaryExpr.Operator.MINUS) {
            return constant(u.getExpression()).map(v -> -v);
        }
        return Optional.empty();
    }

    private static Optional<String> unchecked(CastExpr cast) {
        if (!(cast.getType() instanceof ClassOrInterfaceType target)) {
            return Optional.empty();
        }
        boolean typeVariable = isTypeVariable(target, cast);
        boolean parameterized = target.getTypeArguments()
                .map(args -> args.stream().anyMatch(a -> !isUnboundedWildcard(a))).orElse(false);
        if (!typeVariable && !parameterized) {
            return Optional.empty();
        }
        Optional<ResolvedType> source = SymbolResolver.typeOf(cast.getExpression());
        if (source.isEmpty() || !source.get().isReferenceType() && !source.get().isTypeVariable()) {
            return Optional.empty();
        }
        ResolvedType from = source.get();
        if (typeVariable ? from.isTypeVariable() && from.describe().equals(target.getNameAsString())
                : hasTypeArguments(from)) {
            return Optional.empty();
        }
        return Optional.of("Unchecked cast from " + from.describe() + " to " + target.asString()
                + ": generic type arguments are not checked at run time.");
    }

    private static boolean hasTypeArguments(ResolvedType type) {
        if (!type.isReferenceType()) {
            return false;
        }
        ResolvedReferenceType reference = type.asReferenceType();
        return !reference.isRawType() && !reference.typeParametersValues().isEmpty();
    }

    private static boolean isUnboundedWildcard(Type argument) {
        return argument instanceof WildcardType w && w.getExtendedType().isEmpty() && w.getSuperType().isEmpty();
    }

    /** A simple name declared as a type parameter of an enclosing method, constructor or type. */
    private static boolean isTypeVariable(ClassOrInterfaceType target, CastExpr cast) {
        if (target.getScope().isPresent() || target.getTypeArguments().isPresent()) {
            return false;
        }
        String name = target.getNameAsString();
        for (Node n = cast; n != null; n = n.getParentNode().orElse(null)) {
            if (n instanceof NodeWithTypeParameters<?> generic
                    && generic.getTypeParameters().stream().anyMatch(p -> p.getNameAsString().equals(name))) {
                return true;
            }
        }
        return false;
    }

    private static String fixFor(CastExpr cast) {
        return cast.getType().isPrimitiveType()
                ? "Check the value's range before casting, or keep the wider type."
                : "Avoid the cast with a properly typed variable, or check each element's type before use.";
    }
}
