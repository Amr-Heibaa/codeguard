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

- Resolution sees only the submitted file and the **unqualified exported packages of the running JDK's own modules** (boot/platform loader): `java.*`, `javax.*`, and e.g. `org.w3c.dom`, `org.xml.sax`, `com.sun.net.httpserver`, `jdk.jfr` (D-029/D-049). Non-exported internals (`jdk.internal.*`) and the analyzer's own classpath (Spring, JUnit, CodeGuard) are not visible. Classes are loaded, never initialized; nothing is downloaded.
- `UNRESOLVED_CONTEXT` is added when an import is outside that set, or any outermost type reference (field, parameter, `extends`, `new`, generics) does not resolve, including same-package types and fully qualified external names. Members of those types resolve to empty.
- Not covered by `UNRESOLVED_CONTEXT`: static calls on an unknown name (`Foo.bar()`, a `NameExpr` scope) and undeclared variables/methods. These are compiler-owned (`cant.resolve*` → VAR-02) and simply resolve to empty here.
- Malformed source: `AST_UNAVAILABLE` and no tree, so AST rules skip instead of reporting on recovered structure. Syntax findings come from the compiler rules (SYN-*).
- Java 21 language level (records, sealed types, pattern matching, text blocks). Preview features are not enabled.
- Tabs count as one column (JavaParser default), matching UTF-16 code-unit columns.

## Verification evidence (2026-12-13, JDK 21.0.13, Windows)

| Check | Evidence |
|---|---|
| JDK-only resolution incl. non-`java.*` JDK packages | `AstBoundaryTest.exportedJdkPackagesOutsideJavaAndJavaxResolve` (`org.w3c.dom.Document` resolves, no limitation) |
| JDK internals and app classpath hidden | `nonExportedJdkInternalsAreNotResolvable`; `AstParserTest.applicationClasspathIsNotVisibleToTheResolver` (CodeGuard `Defect`, JUnit `Test`) |
| Unresolved context disclosed | `unimportedExternalTypesAreDisclosed`, `AstParserTest.missingExternalClassIsALimitationAndResolvesToEmpty`; no false positive: `typesDeclaredInTheFileAndGenericsAreNotExternal` |
| Unknowns not guessed | `unresolvedSymbolsAreEmptyNotGuessed`: declaration and type empty, no AST limitation |
| Malformed code | `AstParserTest.malformedSourceNeverThrowsAndHidesTheRecoveredTree`, `garbageSourceIsExplicitNotAnException` |
| No network (by design, partially probed) | The resolver uses only reflection on JDK classes and the parser reads an in-memory string; neither has a network code path. `noProxySelectorLookupsDuringParseAndResolution`: a recording default `ProxySelector` saw zero lookups. That catches proxy-aware connections (URL connections, TCP sockets created via `java.net.Socket`) only. It does **not** prove network isolation: DNS lookups, UDP, and NIO channels opened directly are not observed, and the test ran on a networked machine. Process-level isolation is the worker's job (CG-15/SECURITY), not this layer. |
| Offline build | `./mvnw -o -B verify` (Maven offline, dependencies already in the local repository): BUILD SUCCESS, analyzer-core 31 tests, api 1 |
