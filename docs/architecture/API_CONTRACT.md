# API & worker contract — DRAFT for CG-14 freeze

Approved: two endpoints, JSON REST, synchronous analysis, statuses COMPLETE/PARTIAL/FAILED, confidence DEFINITE/POTENTIAL, local worker, client-side HTML/JSON export. The exact field names, nullable ranges, rule status enum, IPC format, HTTP error envelope, validation semantics and ID mapping below are proposed starting points; freeze and version them with all owners in CG-14 before downstream acceptance. Do not code a divergent contract or treat examples as observed results.

## POST /api/v1/analyses

Request: JSON with `fileName` (safe basename, `.java`) and `sourceCode` (one Java file). UTF-8 128 KiB, 5,000 lines, no empty/invalid input, one concurrent analysis. Client tracks exact input snapshot; do not persist raw source. JSON body overhead is not the source size, so align server body limit with escaped data and enforce decoded UTF-8 bytes. Decide LF/CRLF/trailing-newline counting consistently with tests. Do not use uploaded path as filesystem path.

Example request/response fixtures in [fixtures](fixtures/). They are illustrative, not actual analyzer output. Fields proposed: `analysisId` UUID, `fileName`, `status`, `analyzedAt` UTC ISO instant, `durationMs` nonnegative, `defects`, `summary`, `limitations`, `ruleStatuses`. Defect: `id`, `ruleId`, `category` (SYNTAX/VARIABLE/LOGIC/QUALITY working values), `severity` (CRITICAL/HIGH/MEDIUM/LOW), `confidence`, `title`, `description`, `fileName`, nullable `location`, `suggestedFix`. Location uses 1-based lines and columns, proposed UTF-16 code units for Monaco; specify exclusive end coordinates and unknown values in freeze. No fabricated positions. `summary.totalDefects` and per-severity/category totals reconcile with unique defects. `limitations` explicitly describes skipped/unsupported or failed analysis, not proof of correctness. `ruleStatuses` proposed EXECUTED/SKIPPED/FAILED with reasons.

Analysis status COMPLETE means all planned stages/rules completed within scope, not no defects. PARTIAL means some meaningful findings but incomplete coverage (skipped/failed rule/stage); FAILED means no valid useful analysis result. Distinguish result-status from transport errors. Draft HTTP policy: 200 for completed analysis result including PARTIAL and an explicitly represented FAILED outcome when the operation produced a valid envelope; 400 invalid request, 413 too large, 429 busy, 500 internal failure, 504 timeout. CG-14 must pin exact FAILED/timeout behavior and error envelope. Never treat syntax errors as automatically HTTP 400.

## GET /api/v1/rules

Catalog of stable IDs, category, name, description, supported detection pattern, default severity/confidence where applicable, thresholds, limitations. Real catalog must reflect production registry. No live rule-edit endpoint or DB. Proposed list envelope and fixture shapes need freeze.

## Internal interfaces / IPC

Proposed `AnalysisRule`: `getId()`, `getCategory()`, `analyze(AnalysisContext)` returning `List<Defect>`; independently testable. Core owns DTOs and analysis context shared AST/tokens/diagnostics and available prerequisites. Stage errors and unknown symbols produce limitations/skips. Registry maps diagnostic ownership to avoid duplicate findings. Worker stdin/stdout JSON with explicit version/framing, capped bytes, stderr separate, process lifetime controlled by API, kill after 10s, no raw-source logging. Exact schema, max output and memory settings require early worker prototype validation (CG-15). No user-controlled command line or shell. Do not expose worker via HTTP.

## Freeze checklist CG-14

- Stable 21 rule IDs mapped to 22 checklist entries; taxonomy and severity/confidence semantics; diagnostics ownership.
- Immutable Java records / TS types; versioned schema, fixtures, validation, nullability and coordinate units.
- Transport vs business statuses; partial and failure cases; one concurrency gate; timeout semantics.
- Worker input/output framing and limits; rule prerequisites and dedup keys; deterministic output ordering.
- Team acknowledgment, serialization round-trip and matching TS fixtures. Update this file to FROZEN v1 only after independent review/approval and publish via PR.
