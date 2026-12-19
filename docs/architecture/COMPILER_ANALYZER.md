# Compiler analyzer and syntax rules (CG-16)

Code: `backend/analyzer-core/.../core/compiler`. Fixture: [compiler-diagnostics.example.json](fixtures/compiler-diagnostics.example.json) (real JDK 21 output, checked by `CompilerFixtureTest`).

## Use (engine, CG-18)

Done by `AnalysisEngine` ([ANALYSIS_ENGINE.md](ANALYSIS_ENGINE.md)); rules and the API never call this directly.

```java
CompilerAnalyzer.Output out = CompilerAnalyzer.analyze(fileName, sourceCode); // fileName already validated
AnalysisContext ctx = SharedAnalysisContext.of(fileName, sourceCode, out.diagnostics());
// run SyntaxRules.all() and the other rules on ctx; add out.limitations() to the result
```

- **Rule statuses:** when `out.limitations()` contains `SEMANTIC_ANALYSIS_SKIPPED`, record the compiler-owned semantic rules (owners in the table other than SYN-*: VAR-02, VAR-03, VAR-04, LOG-01, LOG-02, LOG-05) as `SKIPPED` with that reason instead of running them, so the result is `PARTIAL`, not a clean `COMPLETE`. SYN-* still run.
- Called once per request, inside the worker. Needs a JDK (`ToolProvider.getSystemJavaCompiler()`); throws `IllegalStateException` on a JRE.
- javac runs in memory: `JavacTask.parse()`, then `analyze()` only if parsing had no errors. `generate()` is never called and the file manager refuses all output, so no bytecode is produced or executed (D-018).
- Options: `--release 21 -proc:none -implicit:none -Xlint:none`. Class, source and annotation-processor paths are empty, so submitted code sees only the Java 21 platform, never the worker's classpath.
- `CompilerDiagnostic.code` is javac's key (e.g. `compiler.err.expected`); `message` is javac's English text (`Locale.ROOT`), may span lines. Identical diagnostics are dropped.
- Locations come from javac char offsets: 1-based, UTF-16 columns (no tab expansion), `\n`, `\r`, `\r\n` each end a line. Parser errors are usually zero-width (start = end). No position → `null`. A leading BOM is compiled as a space, so columns still match the submitted text.

## Limitations returned

| Code | When |
|---|---|
| `SEMANTIC_ANALYSIS_SKIPPED` | Parse errors: semantic checks (VAR-02..04, LOG-01, LOG-02, LOG-05) did not run |
| `FLOW_ANALYSIS_SKIPPED` | An error outside the flow pass, or any error with several top-level classes: flow checks (VAR-03, LOG-02, LOG-05) did not run or did not finish (CG-18) |
| `UNRESOLVED_CONTEXT` | `compiler.err.doesnt.exist` / `cant.access`: missing external package or type |
| `UNMAPPED_COMPILER_DIAGNOSTIC` | An error code no rule owns; message lists the codes |

## Code → rule table

`DiagnosticOwnership.TABLE` is the single source (tested in `SyntaxRulesTest`). Ownership is per code, not per argument: `compiler.err.expected` covers every "X expected", including `<identifier> expected` on a bad name.

| Rule | javac codes |
|---|---|
| SYN-01 | `expected`, `expected2`, `expected3`, `expected4` |
| SYN-02 | `premature.eof` (missing closing brace), `unclosed.str.lit`, `unclosed.char.lit`, `unclosed.text.block`, `unclosed.comment` |
| SYN-03 | `invalid.meth.decl.ret.type.req`, `already.defined`, `repeated.modifier`, `illegal.combination.of.modifiers`, `restricted.type.not.allowed.here`, `varargs.must.be.last` |
| VAR-02 | `cant.resolve`, `cant.resolve.location` |
| VAR-03 | `var.might.not.have.been.initialized` |
| VAR-04 | `prob.found.req` |
| LOG-01 | `incomparable.types` (`==`/`!=` between types that can never be equal; CG-33) |
| LOG-02 | `unreachable.stmt` |
| LOG-05 | `missing.ret.stmt` |

(All codes are prefixed `compiler.err.`.) Adding a code: add it to the table and a test case; keep one owner per code.

## Downstream handoff

- **Compiler-owned rules (CG-25, CG-26, CG-33, CG-36):** reuse `new CompilerDiagnosticRule("VAR-03", fix)`. It reports owned ERROR codes, one defect per location (dedup `ruleId + location`), with catalog severity/confidence/title and javac's message.
- **VAR-02 (CG-25):** `cant.resolve.location` also fires for an unknown *class* and for `Missing.call()` after a failed import (javac says `kindname.variable`). With `UNRESOLVED_CONTEXT` present, names from unresolved imports must not become VAR-02 defects; `message` contains `symbol:   variable x` vs `class X`. Wildcard imports (`import org.example.*;`) give no name to match and javac may report the cascade before `doesnt.exist` (fixture `missing-dependency-wildcard`); static imports from a missing class add `static.imp.only.classes.and.interfaces` and `cant.resolve.location.args` (unowned → `UNMAPPED_COMPILER_DIAGNOSTIC`).
- **VAR-02..04 (CG-25, done):** `VariableRules.all()`. VAR-03/VAR-04 report every owned code. VAR-02 reports a `cant.resolve*` only when javac's symbol kind is `variable` (an unknown class or method is not an undefined variable; unresolved types are disclosed by the AST layer's `UNRESOLVED_CONTEXT`). When an unresolved import exists, a name used as a qualifier (`Util.count()`, `Helper.MAX`) or equal to an imported simple name is skipped as uncertain; other undefined names are still reported. The symbol kind is the one place the `message` text is read.
- **LOG-01/LOG-02 (CG-33):** `ConditionalExpressionRule` and `DeadCodeRule` wrap a `CompilerDiagnosticRule` and add bounded AST findings when the tree exists (RULE_CATALOG). `operator.cant.be.applied` and `operator.cant.be.applied.1` stay unmapped: they also cover arithmetic (`"a" - 1`), so one owner per code would misclassify them. A non-boolean condition (`if (x = 5)` with an `int`) is `prob.found.req`, owned by VAR-04.
- **Flow codes:** javac reports flow errors (`unreachable.stmt`, `missing.ret.stmt`, `var.might.not.have.been.initialized`) only when attribution had no errors; a file with a type error hides them, which `FLOW_ANALYSIS_SKIPPED` discloses.
- **AST rules:** must not report what a compiler-owned code covers (API_CONTRACT dedup).

## Limits

- Detects only what javac reports; no speculative repair or guessed rule. Error recovery may report one mistake as several codes or omit later ones (javac stops at 100 errors).
- Messages are JDK-version text; tests and clients key on `code`, never on `message`.
