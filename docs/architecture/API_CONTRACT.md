# API & worker contract — v1 (FROZEN, CG-14)

Status: **v1 frozen** when the CG-14 PR merges to `main`. Owner acknowledgment (M1–M4) is recorded in Jira CG-14. Any change after freeze needs a [decision change](../templates/DECISION_CHANGE.md) and a v2 path (`/api/v2`, worker `protocolVersion: 2`); do not edit v1 shapes in place.

Sources of truth, which tests keep identical:

- Java: `backend/analyzer-core/src/main/java/com/codeguard/core/contract/` (records, enums, `AnalysisRule`, `AnalysisContext`, `RuleCatalog`, `RequestValidator`).
- TypeScript: `frontend/src/types/contract.ts`.
- Fixtures: [fixtures/](fixtures/) — both test suites read the same files (`ContractV1Test`, `contract.test.ts`).

## Conventions

- JSON, UTF-8, camelCase fields. Every field is always present; optional values are `null`, never omitted. Unknown request fields are rejected (400).
- Enums are upper-case strings: see [fixtures/enums.json](fixtures/enums.json).
- `SourceLocation`: `startLine`, `startColumn`, `endLine`, `endColumn`; 1-based lines and columns; columns count **UTF-16 code units** (Monaco); **end is exclusive**. An unknown position is `location: null`; coordinates are never invented.
- `analyzedAt`: UTC ISO-8601 instant. `durationMs`: non-negative integer. `analysisId`: UUID.

## POST /api/v1/analyses

Request `AnalysisRequest`: `fileName`, `sourceCode` (both required).

Validation (`RequestValidator`, the API runs it before starting a worker):

| Check | Failure |
|---|---|
| `fileName` matches `[A-Za-z_$][A-Za-z0-9_$]{0,99}\.java` (no path, used only as a label) | 400 `INVALID_REQUEST` |
| `sourceCode` present and not blank | 400 `INVALID_REQUEST` |
| `sourceCode` ≤ 131,072 UTF-8 bytes (decoded source, not JSON body) | 413 `SOURCE_TOO_LARGE` |
| ≤ 5,000 lines: split on CRLF, CR or LF; one trailing terminator does not add a line | 413 `SOURCE_TOO_LARGE` |

Code that does not compile is a **valid request**: syntax errors are findings, never HTTP 400.

### HTTP status vs analysis status

| HTTP | Body | When |
|---|---|---|
| 200 | `AnalysisResult` | The worker returned a valid result: `COMPLETE`, `PARTIAL` or `FAILED` |
| 400 | `ErrorResponse` `INVALID_REQUEST` | Malformed JSON, unknown fields, failed validation |
| 413 | `ErrorResponse` `SOURCE_TOO_LARGE` | Size or line limit exceeded |
| 429 | `ErrorResponse` `ANALYZER_BUSY` | Another analysis is running (one at a time); client may retry |
| 500 | `ErrorResponse` `INTERNAL_ERROR` | Worker crashed, non-zero exit, malformed/oversized output, protocol version mismatch |
| 504 | `ErrorResponse` `ANALYSIS_TIMEOUT` | Worker exceeded 10 s and was killed; no partial result is returned |

`ErrorResponse`: `code`, `message`. Messages never contain submitted source.

### AnalysisResult

`analysisId`, `fileName`, `status`, `analyzedAt`, `durationMs`, `summary`, `defects`, `limitations`, `ruleStatuses`.

- `status` is derived from `ruleStatuses` (`AnalysisStatus.from`): all `EXECUTED` → `COMPLETE`; some → `PARTIAL`; none → `FAILED`. `COMPLETE` says nothing about defect count and is not a proof of correctness.
- `ruleStatuses`: exactly one per rule, in catalog order. `status` `EXECUTED`/`SKIPPED`/`FAILED`; `reason` is `null` iff `EXECUTED`.
- `limitations`: `{code, message}`; required (non-empty) when status is not `COMPLETE`. Initial codes: `UNRESOLVED_CONTEXT`, `ANALYSIS_FAILURE`, `UNMAPPED_COMPILER_DIAGNOSTIC`; CG-23 adds `AST_UNAVAILABLE`; CG-16 adds `SEMANTIC_ANALYSIS_SKIPPED`; CG-18 adds `RULES_SKIPPED` and `FLOW_ANALYSIS_SKIPPED` ([ANALYSIS_ENGINE.md](ANALYSIS_ENGINE.md)); new codes may be added without a version bump (clients display `message`).
- `summary`: `totalDefects`, `critical`, `high`, `medium`, `low`, `byCategory` (all four categories, zero-filled). Must equal `Summary.of(defects)`.
- `Defect`: `id`, `ruleId`, `category`, `severity`, `confidence`, `title`, `description`, `fileName`, `location` (nullable), `suggestedFix` (nullable when no safe rule-based fix). Severity is set per finding; the catalog's default is typical, not fixed (spec "Severity and confidence").
- Ordering is deterministic: defects sorted by `startLine`, `startColumn` (null locations last), then `ruleId`; `id` is `defect-<n>` in that order.

## GET /api/v1/rules

`200` with `RuleCatalogResponse { rules: RuleInfo[] }`, equal to `RuleCatalog.V1` ([fixtures/rules.example.json](fixtures/rules.example.json)). `RuleInfo`: `id`, `category`, `requirementId`, `name`, `scope`, `defaultSeverity`, `defaultConfidence`, `checklistEntries`, `threshold` (nullable), `limitations`. Read-only; no rule-edit endpoint.

## Rule SPI (analyzer-core)

```java
public interface AnalysisRule {
    String id();                 // stable ID from RuleCatalog
    Category category();
    List<Defect> analyze(AnalysisContext context);
}
```

- Return findings (empty list when none). Throw `RuleSkippedException(reason)` when a prerequisite is missing → `SKIPPED`. Any other exception → `FAILED` with a generic reason; other rules still run.
- `AnalysisContext` is read-only and shared per request: `fileName()`, `sourceCode()`, `diagnostics()` (javac, captured once), `ast()` (single shared JavaParser AST, added by CG-23; see [AST_INTERFACE.md](AST_INTERFACE.md)); rules never re-parse.
- Rules are independent: no rule reads another rule's output.

### Diagnostics ownership and dedup

- Each javac diagnostic code (`CompilerDiagnostic.code`, e.g. `compiler.err.expected`) is owned by **at most one** rule. The code→rule table lives with the compiler analyzer (CG-16, [COMPILER_ANALYZER.md](COMPILER_ANALYZER.md)) and is tested there. Initial ownership: missing separators/braces → SYN-01; unclosed delimiters/literals → SYN-02; invalid declarations → SYN-03; `cant.resolve*` variables → VAR-02; `var.might.not.have.been.initialized` → VAR-03; `prob.found.req` incompatible types → VAR-04; `unreachable.stmt` → LOG-02; `missing.ret.stmt` → LOG-05.
- An error diagnostic no rule owns becomes limitation `UNMAPPED_COMPILER_DIAGNOSTIC`, never a guessed rule.
- AST rules must not report what a compiler-owned code already covers. Dedup key within a rule: `ruleId` + `location`.

## Worker IPC (API ↔ analyzer-worker)

- Process started by the API with fixed arguments (no shell, no user-controlled arguments), one at a time.
- stdin: one UTF-8 JSON `WorkerRequest {protocolVersion: 1, analysisId, fileName, sourceCode}`, then stdin is closed.
- stdout: exactly one UTF-8 JSON `WorkerResponse {protocolVersion: 1, result: AnalysisResult}`, then exit code 0. Proposed stdout cap 4 MiB (validated in CG-15).
- stderr: operational messages only, never source; capped and not persisted.
- API kills the worker at 10 s → 504. Non-zero exit, malformed or oversized stdout, or `protocolVersion` ≠ 1 → 500. Fixtures: [worker-request](fixtures/worker-request.example.json), [worker-response](fixtures/worker-response.example.json).

## Mocking without a worker

Front-end and API work can stub both endpoints with the fixtures as-is: they are valid v1 bodies for every status and the error envelope.

## Open items (not blocking v1)

- Worker stdout cap and JVM memory flags: measured in CG-15 (4 MiB cap kept); see [analyzer-worker/README.md](../../backend/analyzer-worker/README.md).
- ~~Final javac code→rule table: CG-16.~~ Done: [COMPILER_ANALYZER.md](COMPILER_ANALYZER.md).
- ~~AST accessor on `AnalysisContext`: CG-23 (additive).~~ Done: [AST_INTERFACE.md](AST_INTERFACE.md).
