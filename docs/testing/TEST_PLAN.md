# Test plan — CG-39

Status: plan, traceability and fixtures ready; **system test execution not started** (CG-40). Unit and engine-level results quoted here come from automated tests in the repository; no system-level result is claimed.

## 1. Scope

In scope: the approved 45 FR, 12 NFR and 22 official checklist entries, which map to 21 distinct rules (VAR-01 covers two entries). [RTM.csv](RTM.csv) traces all 79 rows to Jira tasks and test IDs; [TEST_CASES.csv](TEST_CASES.csv) holds the 64 system test cases (D-057 target 50–70): 42 rule cases (one positive and one negative per rule) and 22 cross-cutting cases (input, limits, worker isolation, UI, export, boundaries, performance, architecture).

Out of scope: proving termination or correctness of arbitrary programs, languages other than Java 21, multi-file projects, and anything the rule catalog lists as unsupported ([RULE_CATALOG.md](../architecture/RULE_CATALOG.md)). A rule that does not report an unsupported pattern is not a failure.

## 2. Test levels

| Level | What | Tools | Where | Run by |
|---|---|---|---|---|
| Unit | Each rule alone, parser and symbol resolver, compiler ownership, engine aggregation | JUnit 5 | `backend/analyzer-core/src/test` | CI `backend` on every PR |
| Engine fixtures | Every file in `samples/` through `AnalysisEngine` with `RuleRegistry.standard()`, exact `RULE@line` set | JUnit 5, `SampleFixturesTest` | same | CI `backend` |
| Worker / API | Process isolation, limits, timeout, busy, HTTP mapping, packaged jar | JUnit 5, MockMvc, real JVMs (`WorkerLauncherTest`, `AnalysisApiTest`, `PackagedApiIT`) | `backend/analyzer-worker`, `backend/api` | CI `backend` |
| Frontend | Editor, routes, dashboard, details, stale state, markers, export | Vitest, React Testing Library | `frontend/src/**/*.test.tsx` | CI `frontend` |
| System | TC-001..064 against the running release candidate (API on loopback + UI) | Browser, `curl`, this plan | release candidate | CG-40 (M3), report CG-42 |

A unit or engine result is evidence for the RTM row as `UNIT-TESTED`; only a CG-40 execution on the release candidate makes a row `PASSED`.

## 3. Fixtures and owners

All fixtures are synthetic and live in `samples/`. Expected findings are pinned by `SampleFixturesTest` and repeated in TEST_CASES.csv; when a rule changes its output, its owner updates both in the same PR.

| Fixture | Rules (positive) | Owner |
|---|---|---|
| `samples/syntax/MissingSemicolon.java`, `UnclosedString.java`, `InvalidDeclaration.java` | SYN-01, SYN-02, SYN-03 | M1 (CG-16) |
| `samples/variables/UnusedLocal.java`, `UndefinedVariable.java`, `UninitializedVariable.java`, `IncompatibleType.java`, `UnsafeConversion.java` | VAR-01..05 | M2 (CG-24..26, CG-30) |
| `samples/logic/IncorrectCondition.java`, `DeadCode.java`, `EmptyBranch.java`, `InfiniteLoop.java`, `MissingReturn.java`, `WrongLoopCondition.java`, `DivisionByZero.java` | LOG-01..07 | M3 (CG-33..36, CG-40) |
| `samples/maintainability/DuplicateCode.java`, `MissingDocumentation.java`, `PoorNaming.java`, `DeepNesting.java`, `LongMethod.java`, `TooManyParameters.java` | QUAL-01..06 | M4 (CG-43..45, CG-52) |
| `samples/valid/ValidExample.java`, `CorrectedLogic.java`, `CorrectedVariables.java` | negatives: no finding of the rule under test | M3 |

Boundary inputs (29/30 tokens, 50/51 lines, 5/6 parameters, depth 3/4, 128 KiB, 5,000 lines) are generated inside the unit tests and by the tester for TC-044/045, not stored as files.

## 4. Environment

Record for every execution: commit SHA, OS and version, CPU and RAM, JDK (`java -version`, must be 21), Maven wrapper version, Node and npm versions, browser, start command, and whether the worker JVM was already warm. Measure worker startup separately from analysis time.

| Item | Target |
|---|---|
| Java | JDK 21 (enforcer rejects others) |
| Build | `backend/./mvnw -B verify`; `frontend/npm ci && npm run lint && npm test && npm run build` (Node >= 22.22) |
| OS | Windows and Linux where available; a missing platform is recorded as a gap, not a pass |
| Network | Loopback only; no outbound traffic expected or allowed during analysis |
| Performance | 1,000-line file analyzed within 5 s (NFR-001); hard limit 10 s; 128 KiB; 5,000 lines; one concurrent analysis |

Planning reference run (not a CG-40 execution): Linux x86_64, 2 vCPU, 7 GiB RAM, OpenJDK 21.0.13, `analyzer-core` unit and engine-fixture tests only, 18 Dec 2026.

## 5. Roles

| Role | Member | Responsibility |
|---|---|---|
| Plan, RTM, fixtures, system test, execution report | M3 (CG-39, CG-40, CG-42) | Owns this plan and its updates |
| Rule unit tests | Each rule owner | Positive, negative and boundary tests in the rule's PR |
| Variable and workspace integration | M2 (CG-30) | Input flow, variable rules through the API |
| Maintainability and report integration | M4 (CG-52) | Quality rules through the API, export parity and escaping |
| Release decision | M1 (CG-22) | Reviews the CG-42 report and decides |

Review pairs follow CONTRIBUTING.md (M1↔M3, M2↔M4).

## 6. Entry and exit criteria

Entry (system test): CG-19 merged (all 21 rules registered), release candidate tagged, CI green on it, fixtures and this plan merged, environment recorded.

Exit: every TC executed or explicitly marked SKIPPED/NOT RUN with a reason; all FR, NFR and checklist rows traced to an actual result; no open CRITICAL or HIGH defect; performance measured and compared with the target; security and isolation cases (TC-046, 049, 050, 051, 056) passed; clean-start run documented. Any unmet target is reported, never hidden.

## 7. Risks

| Risk | Effect | Mitigation |
|---|---|---|
| QUAL-02 and QUAL-03 are merged (CG-44) but not registered in `RuleRegistry.standard()` | TC-033..036 fail through the API; every analysis is `PARTIAL` | Resolved in CG-19: both registered; `SampleFixturesTest` and `PackagedApiIT` check the QUAL-02/03 samples in process and through the real API |
| Late merges of rule PRs before the 17 Dec feature freeze | Fixture expectations drift | Rule owners update `SampleFixturesTest` and TEST_CASES.csv in the same PR |
| `operator.cant.be.applied*` javac errors are unmapped | Some invalid conditions only appear as `UNMAPPED_COMPILER_DIAGNOSTIC` | Documented in COMPILER_ANALYZER.md; decision for M1 |
| Static analysis limits (POTENTIAL findings, unsupported patterns) | Testers may read a missed pattern as a bug | Check RULE_CATALOG scope before logging a defect |
| Single platform available | Portability unverified | Record as a gap in CG-42 |
| Timing varies with JVM warm-up | Misleading performance numbers | Report cold and warm runs separately, with hardware |

## 8. Evidence conventions

- Each executed case records: test ID, date, commit, environment, command or UI steps, expected, actual, status (PASS, FAIL, SKIPPED, NOT RUN), evidence link (CI run, sanitized log, screenshot path) and defect key.
- A failure gets a Jira bug with the test ID in its summary; the retest links the fixing PR.
- Status words in RTM.csv and TEST_CASES.csv: `PLANNED`/`NOT RUN` (no executed evidence), `UNIT-TESTED` (unit or engine-level evidence), `INTEGRATION-TESTED` (automated component integration such as a packaged API/worker or frontend export test), and `PASSED`/`FAILED` only for CG-40 system execution on the release candidate. Integration evidence does not claim a system-test verdict.
- No fabricated results, screenshots or timings; synthetic fixtures only; no real submitted source in evidence. The report template is [TEST_EXECUTION_TEMPLATE.md](TEST_EXECUTION_TEMPLATE.md).
