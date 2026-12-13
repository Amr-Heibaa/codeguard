package com.codeguard.core.ast;

import com.codeguard.core.contract.SourceLocation;
import com.github.javaparser.ast.Node;

/** Converts JavaParser ranges (1-based, inclusive end) to contract locations (1-based, exclusive end). */
public final class SourceLocations {
    private SourceLocations() {}

    /** Location of the node, or {@code null} when it has no range; positions are never invented. */
    public static SourceLocation of(Node node) {
        return node.getRange()
                .map(r -> new SourceLocation(r.begin.line, r.begin.column, r.end.line, r.end.column + 1))
                .orElse(null);
    }
}
