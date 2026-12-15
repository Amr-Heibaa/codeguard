# Contract v1 fixtures

Synthetic, hand-written examples of the frozen v1 contract ([API_CONTRACT.md](../API_CONTRACT.md)). They are not analyzer output and not an acceptance oracle for rule behavior.

Both languages test against these same files, so a field or enum change must update the fixture, the Java records (`backend/analyzer-core/.../core/contract`) and the TS types (`frontend/src/types/contract.ts`) in one PR:

- Java: `ContractV1Test` round-trips every fixture with unknown/missing fields rejected, checks enums, rule IDs, summary reconciliation, status derivation and request validation.
- TypeScript: `contract.test.ts` checks every object's keys against the TS interfaces and every enum value against `enums.json`.

| File | Shape |
|---|---|
| `request.example.json` | valid `AnalysisRequest` |
| `request.invalid.json` | request cases with the expected error code (`VALID` = accepted) |
| `complete/partial/failed.example.json` | `AnalysisResult` per status; `partial` shows a `null` (unknown) location |
| `error.example.json` | `ErrorResponse` |
| `rules.example.json` | `GET /api/v1/rules` body, equal to `RuleCatalog.V1` |
| `worker-request/response.example.json` | worker IPC messages |
| `enums.json` | every enum value and rule ID, in order |
| `compiler-diagnostics.example.json` | **real** CG-16 compiler output (codes, owners, locations, limitations); checked by `CompilerFixtureTest` |
| `engine-results.example.json` | **real** CG-18 engine output: a mixed result and a compiler-only one (`cases[].result` is an `AnalysisResult`); checked by `EngineFixtureTest` |
