# CG-30 — Variable and workspace integration evidence

Integration level only. These runs make the RTM rows `UNIT-TESTED`; the system run on the release candidate (CG-40) still decides `PASSED`/`FAILED`. The `Actual result` column of TEST_CASES.csv is left for CG-40.

- Base: `main` at `5707f0a` (CG-19 and CG-20 merged), branch `feature/cg-30-variable-integration-tests`
- Environment: Windows 11, JDK 21.0.11, Node 24.10.0, Chromium (Claude desktop browser pane)
- Sources: the synthetic files in `samples/` and synthetic snippets inside the tests; no real user code

## 1. Automated: packaged jar + real worker over HTTP

`backend/api/src/test/java/com/codeguard/api/VariableWorkspaceIT.java` starts `java -jar api.jar` and sends real `POST /api/v1/analyses` requests. It runs in CI with `./mvnw -B verify` (failsafe), 24 cases:

| Test IDs | Checked |
|---|---|
| TC-007, 009, 011, 013, 015 | Each `samples/variables` file gives exactly one finding: VAR-01@3 LOW, VAR-02@3 CRITICAL, VAR-03@7 CRITICAL, VAR-04@3 CRITICAL, VAR-05@3 MEDIUM POTENTIAL; rule status EXECUTED; VAR-02 and VAR-04 files are PARTIAL with `FLOW_ANALYSIS_SKIPPED` |
| TC-008, 010, 012, 014, 016 | `samples/valid/CorrectedVariables.java`: COMPLETE, no findings, VAR-01..05 all EXECUTED |
| Mixed | VAR-01@3, VAR-05@8, VAR-03@9 in one compiling file; VAR-01@3, VAR-04@4, VAR-02@5 in one file where VAR-03 is SKIPPED |
| TC-061 | Same name in sibling blocks (only the unused one, line 8), a local shadowing a field (line 10), write-only (line 11) and a lambda local (line 13); the field itself is never reported |
| TC-048 | `import org.example.Missing`: `UNRESOLVED_CONTEXT`, no VAR-02 for `Missing`; the real undefined name `nowhere` is still VAR-02 |
| TC-044 | 131,072 UTF-8 bytes (two-byte padding) → 200 COMPLETE; 131,073 → 413 `SOURCE_TOO_LARGE` |
| TC-045 | 5,000 lines → 200 (with and without a final terminator); 5,001 → 413, for LF, CRLF and CR |
| TC-046 | `A.txt`, `A`, `../A.java`, `dir/A.java`, `C:\A.java`, `1A.java`, `A .java`, empty name, empty and blank source, malformed JSON, extra field → 400 `INVALID_REQUEST`; no file with the submitted name is created |
| FR-040 | Re-analysis of edited source gives a new `analysisId` and the updated findings |

Check that the tests can fail: with VAR-05 removed from `RuleRegistry.standard()`, 9 of the 24 cases failed; restored afterwards.

Client side, `frontend/src/lib/source-input.test.ts` checks the same line boundary for LF, CRLF and CR (CI `frontend`).

## 2. Browser check against the real API (TC-043, stale result)

API: `java -jar backend/api/target/api-0.1.0-SNAPSHOT.jar` (127.0.0.1:8080); UI: Vite dev server (localhost:5173).

| Step | Result |
|---|---|
| Upload `samples/variables/UninitializedVariable.java` with the Upload button, then Analyze | File name filled in, 9 lines, COMPLETE, 1 finding: CRITICAL VAR-03 "Uninitialized variable", Line 7, col 16; red marker on line 7 |
| Type in the editor after the result | Result and findings removed, "Input is valid." shown (no stale result) |
| Clear | Editor empty, counter "0 / 5,000 lines" |
| Load sample, Analyze | `Sample.java`, COMPLETE, 9 findings (VAR-01 ×2, LOG-03, LOG-07, QUAL-02 ×4, QUAL-06) |
| Network | Only `localhost:5173` and `127.0.0.1:8080` (CORS preflight 200, analyses 200) |

## 3. Defects and limitations

- No product defect found.
- TC-044's expected result said "HTTP 400 VALIDATION_ERROR"; the frozen contract (API_CONTRACT.md "Request validation") answers 413 `SOURCE_TOO_LARGE`, which is what the API returns. The expected text was corrected.
- 429 and 504 in the UI are covered by unit tests only (CG-29); they were not forced against the real API here.
- Linux was not run; CI (ubuntu) runs the same integration test.
