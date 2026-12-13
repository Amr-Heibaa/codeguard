# Shared AST interface — handoff for rule owners (CG-23)

Additive to API contract v1 (the "AST accessor" open item). Package `com.codeguard.core.ast` in `analyzer-core`.

## What a rule gets

```java
public List<Defect> analyze(AnalysisContext ctx) {
    CompilationUnit cu = ctx.ast().compilationUnit()
            .orElseThrow(() -> new RuleSkippedException("Source could not be parsed"));
    // walk cu: cu.findAll(MethodDeclaration.class), visitors, ...
}
```

| API | Returns |
|---|---|
| `AnalysisContext.ast()` | `ParsedSource`, parsed **once** per request; never re-parse |
| `ParsedSource.compilationUnit()` | `Optional<CompilationUnit>`; empty when parsing did not fully succeed (recovered trees are never exposed) |
| `ParsedSource.limitations()` | `AST_UNAVAILABLE` and/or `UNRESOLVED_CONTEXT` for the result's `limitations` (the engine, CG-18, adds them) |
| `cu.getTokenRange()` | Token stream (stored) |
| `SourceLocations.of(node)` | Contract `SourceLocation` (1-based, UTF-16 columns, exclusive end) or `null` when the node has no range |
| `SymbolResolver.declarationOf(NameExpr)` | Declaring `Parameter`, or the exact `VariableDeclarator` (field if its parent is `FieldDeclaration`); scope and shadowing honored |
| `SymbolResolver.typeOf(Expression)` | `ResolvedType` (e.g. `java.util.List<java.lang.String>`) |
| `SharedAnalysisContext.of(fileName, source, diagnostics)` | Ready context for rule unit tests and the engine |

Resolver lookups return `Optional.empty()` for anything unknown. Empty means **skip the finding, never guess**.

## Rules for rule owners

- Treat the tree as read-only; every rule shares it.
- Do not call `node.resolve()` / `calculateResolvedType()` directly: they throw on unknown symbols. Use `SymbolResolver`.
- Do not report what a compiler-owned diagnostic code already covers (API_CONTRACT "Diagnostics ownership").
- Fixtures for tests: `backend/analyzer-core/src/test/resources/ast/`.

## Limitations (explicit)

- Resolution sees only the submitted file and the standard JDK (`java.*`, `javax.*`, D-029/D-049). The analyzer's own classpath (Spring, JUnit, CodeGuard) is not visible; nothing is downloaded; no network.
- Any import outside the JDK adds `UNRESOLVED_CONTEXT`; members of those types resolve to empty. On-demand non-JDK imports (`import org.x.*;`) are counted by package prefix only.
- Same-package types referenced without an import are not detected as external; they simply resolve to empty.
- Malformed source: `AST_UNAVAILABLE` and no tree; syntax findings come from the compiler rules (SYN-*).
- Java 21 language level (records, sealed types, pattern matching, text blocks). Preview features are not enabled.
- Tabs count as one column (JavaParser default), matching UTF-16 code-unit columns.
