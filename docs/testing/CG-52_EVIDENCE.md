# CG-52 maintainability and report integration evidence

Status: **automated integration evidence only; not a CG-40 system-test verdict**. No row in this change is marked `PASSED` or `FAILED`.

## Task and gates

- Jira key / planning ID: CG-52 / T40 — Maintainability & Report Integration Tests
- Owner / reviewer: M4 / M2 (local public-safe snapshot; live Jira access was unavailable, so current Jira status and assignment are unverified)
- Due date: 2026-12-18
- Branch: `feature/cg-52-integration-tests`, originally based on `origin/main` commit `e61e0e700074f67a965081fdda9c7e756d287f09`, then merged with current `origin/main` commit `1c5a9a9` after PR creation
- Blockers merged to `main`: CG-19 [PR #36](https://github.com/Amr-Heibaa/codeguard/pull/36), CG-46 [PR #28](https://github.com/Amr-Heibaa/codeguard/pull/28), CG-48 [PR #27](https://github.com/Amr-Heibaa/codeguard/pull/27). Their live Jira `Done` status was not independently accessible in this environment.
- Frozen API/rule contracts and D-047/D-059 thresholds are unchanged.

## Environment

- Date/time zone: 2026-12-19, Africa/Cairo
- OS: Windows; exact edition/version and hardware inventory were not available because CIM access was denied
- Java: Eclipse Temurin 21.0.13.1 (`JAVA_HOME` set explicitly for Maven)
- Maven: wrapper 3.10.3
- Node / npm: 22.15.0 / 10.9.2. Node is below the repository requirement `>=22.22.0`; commands completed locally, and CI must retest on its pinned supported Node version.
- Python: 3.10.0

## Automated evidence

| Scope | Command | Result |
|---|---|---|
| Backend, including real packaged API/worker | `backend\mvnw.cmd -B -ntp verify` with Temurin 21 | Post-merge exit 0, BUILD SUCCESS: analyzer-core 495, worker 14, API unit/recovery 43, `PackagedApiIT` 16 and CG-30 `VariableWorkspaceIT` 24; 0 failures/errors/skips |
| Focused report integration | `npm test -- --run src/lib/report.test.ts src/pages/ReportsPage.test.tsx` | Exit 0, 2 files / 43 tests passed |
| Frontend lint | `npm run lint` | Exit 0 |
| Full frontend tests | `npm test` | Post-merge exit 0, 15 files / 178 tests passed |
| Frontend production build | `npm run build` | Exit 0; existing >500 kB chunk warning remains |
| Planning/trace validation | `python scripts/validate_baseline.py` | Exit 0, PASS: 60 decisions, 40 tasks, 70 links, 138 SP, 79 RTM rows, 64 test cases |

`PackagedApiIT` starts the packaged Spring Boot jar, calls the real REST endpoints, and lets the API launch the real worker JVM. Its CG-52 cases verify:

- all 21 public catalog entries equal the frozen catalog and appear in real `ruleStatuses` in catalog order;
- exactly four thresholds: `>= 30 tokens`, `> 3 levels`, `> 50 lines`, `> 5 parameters`;
- QUAL-01–06 positive and negative cases with the target rule `EXECUTED`;
- 29/30 tokens, 50/51 countable lines, 5/6 formal parameters, and nesting depth 3/4.

Vitest consumes two JSON bodies captured from that packaged API run (one `COMPLETE`, one `PARTIAL`). It verifies preview metadata, findings, limitations and every rule status; unchanged JSON round-trip; exact HTML fixture parity; offline CSP/no external resources; inert markup/quotes with Unicode preserved; no-result export disabling; and invalidation after source or file-name edits. Late and superseded response prevention remains covered by `AnalysisProvider.test.tsx`.

Committed evidence fixtures:

- `samples/reports/CG-52-complete-api-response.json`
- `samples/reports/CG-52-complete-codeguard-report.html`
- `samples/reports/CG-52-partial-api-response.json`
- `samples/reports/CG-52-partial-codeguard-report.html`

The JSON files are unmodified synthetic responses captured from the packaged API at base commit `e61e0e7`; the HTML files are the exact output of the production `renderReportHtml` function for those responses. Dynamic IDs, timestamps and durations are retained as evidence, not asserted as stable values.

## TC-031–042 and TC-054–060

| Cases | Automated result | Evidence |
|---|---|---|
| TC-031–036 | QUAL-01–03 positive/negative inputs behaved as expected through REST/worker | `PackagedApiIT#duplicateDocumentationAndNamingCasesRunThroughTheRealApi` |
| TC-037–042 | QUAL-04–06 boundary-derived positive/negative inputs behaved as expected through REST/worker | `PackagedApiIT#maintainabilityThresholdBoundariesRunThroughTheRealApi` |
| TC-054 | Captured current result disappears after source/name edits; export disables; late/superseded results are discarded | `ReportsPage.test.tsx`, `AnalysisProvider.test.tsx` |
| TC-055 | COMPLETE/PARTIAL API JSON round-trips and rendered HTML exactly equals committed offline fixtures; no-result disables export | `report.test.ts`, `ReportsPage.test.tsx`, committed fixtures |
| TC-056 | Script-like text and quotes remain inert; Arabic/Greek Unicode remains readable | `report.test.ts` |
| TC-057–060 | 29/30, 50/51, 5/6 and 3/4 boundaries behaved as frozen | `PackagedApiIT#maintainabilityThresholdBoundariesRunThroughTheRealApi` |

These rows are `INTEGRATION-TESTED`. CG-40 must still execute the release candidate as a system and is the only task authorized by `TEST_PLAN.md` to record `PASSED`/`FAILED` system results.

## Failures, retests and defects

- Initial Maven test compilation failed at the enforcer because the shell inherited JDK 17.0.21. Retest with the installed Temurin 21.0.13.1 passed; no enforcer or POM change was made.
- `py -3 scripts/validate_baseline.py` could not run because the Windows `py` launcher is absent. The same script passed with installed `python` 3.10.0.
- The first one-time fixture capture used the same file for `Start-Process` stdout and stderr, which PowerShell rejects; separate logs corrected it. The first HTML generator path used a non-file `import.meta.url` under Vitest; resolving from `process.cwd()` corrected it. The generator was removed after the committed fixtures were produced.
- After the draft PR opened, `main` advanced with CG-20 and CG-30. Merging `origin/main` produced one RTM conflict; the resolution retained CG-30's re-analysis evidence and CG-52's `INTEGRATION-TESTED` report evidence. The complete Maven, frontend and baseline gates above were rerun after that merge.
- No reproducible product defect was found by CG-52, so there is no defect key or fix retest to link. Failures above were environment/fixture-generation issues, not suppressed application failures.

## Limitations and handoff

- Jira status, assignment and evidence were not updated because no Jira connector was available. M4/M1 must verify live Jira before transition.
- Frontend integration uses captured real API response bodies; it does not start a browser and API in one cross-process E2E test. That release-candidate system flow belongs to CG-40.
- Local Node 22.15.0 is outside the declared engine range, and only Windows was exercised. Supported-Node and Linux evidence depend on CI/CG-40.
- Exact OS/hardware inventory was unavailable; no performance claim is made.
- Existing static-analysis limitations in the rule catalog remain unchanged.
- `npm ci` reported the existing audit state (1 moderate and 1 high vulnerability); no dependency change or automatic audit fix is in CG-52 scope.
- The Vite build's existing large-chunk warning remains; no production bundle refactor is in scope.

AI assistance: OpenAI Codex was used to implement and test this change. The human author must review the fixtures, evidence and diff before merge.
