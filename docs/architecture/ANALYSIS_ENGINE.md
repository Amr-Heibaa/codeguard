# Analysis engine (CG-18)

Code: `backend/analyzer-core/.../core/engine`. Sample responses: [engine-results.example.json](fixtures/engine-results.example.json) (real output, checked by `EngineFixtureTest`).

## Interface

```java
AnalysisResult result = new AnalysisEngine(RuleRegistry.standard()).analyze(analysisId, fileName, sourceCode);
RuleCatalogResponse catalog = RuleRegistry.catalog(); // body of GET /api/v1/rules
```

The request must already have passed `RequestValidator`. The result is a complete v1 `AnalysisResult`. No exception from a stage or rule escapes; out-of-memory and the 10 s limit are the worker launcher's job.

| Class | Role |
|---|---|
| `AnalysisEngine` | javac once, one AST parse, then each rule in catalog order |
| `RuleRegistry` | Implemented rules; rejects unknown IDs, duplicates and a category that differs from the catalog |
| `DefectAggregator` | Dedup, sort, `defect-<n>` IDs |
| `SummaryGenerator` | Totals, status and limitations, derived from the defects and rule statuses |

## Stages and prerequisites

The compiler and AST stages fail independently. Each rule gets exactly one `ruleStatuses` entry:

| Situation | Rules affected | Status |
|---|---|---|
| Not in the registry | that rule | `SKIPPED` "not implemented yet" |
| Compiler stage threw | all owners in `DiagnosticOwnership.TABLE` | `SKIPPED` |
| Syntax errors (`SEMANTIC_ANALYSIS_SKIPPED`) | VAR-02..04, LOG-02, LOG-05; SYN-* still run | `SKIPPED` |
| No AST (parse error or parser threw) | every rule not in the table | `SKIPPED` |
| Rule threw `RuleSkippedException` | that rule | `SKIPPED` with its message |
| Rule threw anything else, overflowed the stack, returned `null`, or reported another rule's ID | that rule; its findings are dropped | `FAILED` |

Overall status is `AnalysisStatus.from(ruleStatuses)`: `COMPLETE`, `PARTIAL` or `FAILED`. **Until all 21 rules are registered, every real analysis is at best `PARTIAL`.**

## Limitations added by the engine

| Code | When |
|---|---|
| `ANALYSIS_FAILURE` | The compiler stage or a rule failed (one entry each; rule IDs listed) |
| `RULES_SKIPPED` | At least one rule did not run; rule IDs listed, reasons in `ruleStatuses` |

Compiler limitations come first, then AST, then these. The same code can appear twice with different messages (`UNRESOLVED_CONTEXT` from both compiler and AST), so clients must not use `code` as a unique key. Exception text is never returned, because it may quote the source.

## Order and dedup

- Order is the frozen v1 order: `startLine`, `startColumn` (unknown locations last), `ruleId`. Jira CG-18 says "severity/location/ID"; the frozen contract wins. Clients can group by severity.
- Ties are broken by end position, severity, confidence, then text, so rule execution order never changes the output.
- Dedup key: `ruleId + location`; the most severe duplicate stays. Two findings of one rule with no location count as the same finding. Findings of different rules at the same place are kept.
- Locations, severity and confidence are passed through as the rule reported them.

## Handoff

- **Rule owners (CG-26, CG-33..36, CG-43..45):** implement `AnalysisRule`, then add it to `RuleRegistry.standard()`. Nothing else in the engine changes. Until then the rule shows as `SKIPPED`. The finding's `id` is provisional; use any value.
- **LOG-02 owner:** LOG-02 owns a javac code, so it runs without an AST check. If it also walks the AST, handle an empty `compilationUnit()` itself.
- **CG-17 (REST API):** the worker already runs this engine; map `WorkerLauncher.Outcome` as described in the [worker README](../../backend/analyzer-worker/README.md). Serve `RuleRegistry.catalog()` for `GET /api/v1/rules`. A `FAILED` analysis is still HTTP 200.
- **CG-46 (rules catalog UI):** catalog shape is unchanged ([rules.example.json](fixtures/rules.example.json)). It lists all 21 rules, implemented or not; per-analysis availability is in `ruleStatuses`.
- **Results UI (CG-37/38):** use `cases[].result` of the sample for a real mixed result and a compiler-only one; use `complete.example.json` for `COMPLETE`.

## Limits

- javac reports flow errors (VAR-03, LOG-02, LOG-05) only when there are no type errors. Those rules then show `EXECUTED` with no finding; fixing the type error may reveal more.
- Very deep nesting (for example 20,000 parentheses) overflows both javac and JavaParser and returns `FAILED` with no findings, not a worker crash.
