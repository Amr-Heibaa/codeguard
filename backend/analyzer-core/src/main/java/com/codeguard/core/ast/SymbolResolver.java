package com.codeguard.core.ast;

import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithVariables;
import com.github.javaparser.resolution.types.ResolvedType;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Safe symbol lookups on a tree from {@link AstParser}. Empty means "unknown" (external type,
 * unsupported construct or solver failure): rules must then skip, never guess.
 */
public final class SymbolResolver {
    private SymbolResolver() {}

    /**
     * Declaring node of a variable use, honoring scope and shadowing: a {@code Parameter}, or the
     * exact {@code VariableDeclarator} of a local or field (field when its parent is a
     * {@code FieldDeclaration}), or a pattern/record node.
     */
    public static Optional<Node> declarationOf(NameExpr name) {
        return attempt(() -> name.resolve().toAst().orElse(null)).map(node -> node instanceof NodeWithVariables<?> vars
                ? vars.getVariables().stream().filter(v -> v.getNameAsString().equals(name.getNameAsString()))
                        .findFirst().<Node>map(v -> v).orElse(node)
                : node);
    }

    /** Static type of an expression, e.g. {@code java.util.List<java.lang.String>}. */
    public static Optional<ResolvedType> typeOf(Expression expression) {
        return attempt(expression::calculateResolvedType);
    }

    private static <T> Optional<T> attempt(Supplier<T> lookup) {
        try {
            return Optional.ofNullable(lookup.get());
        } catch (RuntimeException | StackOverflowError e) {
            // The solver signals unknowns with several unchecked types (UnsolvedSymbolException, UnsupportedOperationException, ...).
            return Optional.empty();
        }
    }
}
