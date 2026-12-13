package com.codeguard.core.contract;

/**
 * Source range: 1-based lines and columns, columns in UTF-16 code units (Monaco),
 * end position exclusive. Unknown positions are a null location, never invented values.
 */
public record SourceLocation(int startLine, int startColumn, int endLine, int endColumn) {
    public SourceLocation {
        if (startLine < 1 || startColumn < 1 || endLine < 1 || endColumn < 1) {
            throw new IllegalArgumentException("Location coordinates are 1-based");
        }
        if (endLine < startLine || (endLine == startLine && endColumn < startColumn)) {
            throw new IllegalArgumentException("Location end precedes start");
        }
    }
}
