package com.codeguard.core.ast;

import com.codeguard.core.contract.Limitation;
import com.github.javaparser.ast.CompilationUnit;
import java.util.List;
import java.util.Optional;

/**
 * Result of the single shared parse. The compilation unit is present only when parsing fully
 * succeeded: a parser-recovered tree is never exposed, so rules cannot report on guessed structure.
 * Tokens: {@code compilationUnit().get().getTokenRange()}. Positions: {@link SourceLocations#of}.
 * Treat the tree as read-only; it is shared by every rule in the request.
 */
public final class ParsedSource {
    private final CompilationUnit unit;
    private final List<Limitation> limitations;

    ParsedSource(CompilationUnit unit, List<Limitation> limitations) {
        this.unit = unit;
        this.limitations = List.copyOf(limitations);
    }

    /** No tree: discloses {@code AST_UNAVAILABLE} with {@code message}, which must not quote source. */
    public static ParsedSource unavailable(String message) {
        return new ParsedSource(null, List.of(new Limitation(AstParser.AST_UNAVAILABLE, message)));
    }

    public Optional<CompilationUnit> compilationUnit() {
        return Optional.ofNullable(unit);
    }

    public boolean isComplete() {
        return unit != null;
    }

    /** Parse/resolution limitations for the result's {@code limitations}; empty when none. */
    public List<Limitation> limitations() {
        return limitations;
    }
}
