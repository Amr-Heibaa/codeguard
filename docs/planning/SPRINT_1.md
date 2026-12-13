# Sprint 1 — Core Implementation & Chapter 12 (CG-2)

Freeze features and chapter artifacts by 17 Dec; implement in parallel against frozen contracts, then integrate real worker and UI.

27 tasks / 101 SP. Ordered by audited Jira rank; completion dependencies are listed below.

## CG-31 (T19) — Chapter 12 Contribution — Test Environment & Execution

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 2 SP | **Window:** 2026-12-13 to 2026-12-16

**Blocked by:** None  
**Blocks:** CG-21

Approved allocation (Jira, 13 Dec 2026): Part B — Test Execution & Test Cycles; sections 12.7.3–12.7.6; printed pages 366–377. Cover preparing the first test cycle, defect lifecycle, entry criteria, selecting final-cycle tests, red/yellow/green/white bins, prioritization and the three test cycles; section 12.6 (test environment) belongs to CG-21; these boundaries supersede the broader task title.

### Execution steps
1. Read the allocated sections privately.
2. Write an original one-page English summary, 4–5 slides, references and speaker notes by 16 Dec.

### Deliverables
Editable contribution and slides.

### Acceptance and test evidence
Accurate to chapter, peer source check, accepted by M1 by 16 Dec.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-41 (T29) — Chapter 12 Contribution — Estimation & Scheduling

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 2 SP | **Window:** 2026-12-13 to 2026-12-16

**Blocked by:** None  
**Blocks:** CG-21

Approved allocation (Jira, 13 Dec 2026): Part C — Test Effort Estimation & Scheduling; sections 12.8–12.9 (incl. 12.8.1–12.8.3); printed pages 377–391. Cover estimated test case counts, function points, test creation and execution effort, scheduling and milestones (Figure 12.2).

### Execution steps
1. Read the allocated sections privately.
2. Write an original one-page English summary, 4–5 slides with example, references and speaker notes by 16 Dec.

### Deliverables
Editable chapter text and slides.

### Acceptance and test evidence
Accurate and accepted by M1 by 16 Dec; peer source check.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-51 (T39) — Chapter 12 Contribution — Test Automation & Tools

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 2 SP | **Window:** 2026-12-13 to 2026-12-16

**Blocked by:** None  
**Blocks:** CG-21

Approved allocation (Jira, 13 Dec 2026): Part D — System Test Automation; sections 12.10–12.16; printed pages 391–403. Cover automation benefits and prerequisites, tool evaluation and selection, test selection guidelines, automated test case characteristics and structure, infrastructure and chapter summary; literature review, references and exercises after 12.16 are shared preparation only.

### Execution steps
1. Read the allocated sections privately.
2. Write an original one-page English summary, 4–5 slides, references and speaker notes by 16 Dec.

### Deliverables
Editable summary contribution, slides.

### Acceptance and test evidence
Accurate, source-checked, accepted by M1 by 16 Dec.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-15 (T03) — Build Isolated JVM Worker Prototype

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 5 SP | **Window:** 2026-12-13 to 2026-12-14

**Blocked by:** CG-14  
**Blocks:** CG-17

### Execution steps
1. Create fixed Java process and bounded JSON IPC.
2. separate stderr, finite heap, controlled arguments, kill on deadline, cleanup.
3. test real parse/analyze slice and OS portability.

### Deliverables
Worker executable/launch helper, isolation tests and run evidence.

### Acceptance and test evidence
10s deadline terminates deliberate test stall, server survives crash/malformed output, no user code execution or persisted source; measure startup.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-16 (T04) — Implement Compiler Analyzer & Syntax Rules

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 5 SP | **Window:** 2026-12-13 to 2026-12-15

**Blocked by:** CG-14  
**Blocks:** CG-18, CG-25, CG-26, CG-33, CG-36

### Execution steps
1. In-memory JavaFileObject, DiagnosticCollector and JavacTask.parse/analyze.
2. no generate.
3. --release 21, -proc:none, explicit restricted paths.
4. stable syntax diagnostics and raw semantic handoff.

### Deliverables
CompilerAnalyzer, mapping, fixtures.

### Acceptance and test evidence
Missing semicolon/bracket/quote/invalid declaration detected where supported; valid and missing dependency cases; no class output; retain positions.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-39 (T27) — Prepare Test Plan, RTM & Test Samples

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 3 SP | **Window:** 2026-12-13 to 2026-12-15

**Blocked by:** CG-14  
**Blocks:** CG-40

### Execution steps
1. Trace 45 FR/12 NFR/22 official entries.
2. design 50–70 meaningful tests, fixture ownership, environment, entry/exit and evidence.

### Deliverables
Test plan, RTM and samples.

### Acceptance and test evidence
No unmapped requirement; positive/negative cases per rule; no invented results.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-18 (T06) — Implement Analysis Engine & Aggregation

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 5 SP | **Window:** 2026-12-14 to 2026-12-15

**Blocked by:** CG-16, CG-23  
**Blocks:** CG-17, CG-46

### Execution steps
1. Compiler and AST independent.
2. shared AST, rule prerequisites/statuses, registry, per-rule errors, stable dedup/sort and summary/limitations.

### Deliverables
Engine, registry, aggregator, summary generator and tests.

### Acceptance and test evidence
One AST per request; deterministic counts; compiler-only partial case, duplicate and failed rule fixtures; no fabricated locations.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-24 (T12) — Unused Variable Detection

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 3 SP | **Window:** 2026-12-14 to 2026-12-15

**Blocked by:** CG-23  
**Blocks:** CG-19

### Execution steps
1. Resolve local declarations by identity, distinguish reads/write-only, scopes/shadowing.
2. avoid unsupported claims about public fields/parameters.

### Deliverables
UnusedVariableRule, supported examples/tests.

### Acceptance and test evidence
Unused/read/write-only and shadowing cases; one rule traces both unused entries.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-25 (T13) — Map Variable Compiler Diagnostics

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 3 SP | **Window:** 2026-12-14 to 2026-12-15

**Blocked by:** CG-16  
**Blocks:** CG-19

### Execution steps
1. Map javac undefined, definite-assignment and incompatible-type diagnostics.
2. distinguish external context and preserve positions.
3. coordinate no duplicate syntax finding.

### Deliverables
Mapping and diagnostic fixtures.

### Acceptance and test evidence
Undefined/uninitialized/incompatible and correct cases; missing external type produces limitation where uncertain.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-34 (T22) — Implement Empty Branch Detection

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 2 SP | **Window:** 2026-12-14 to 2026-12-15

**Blocked by:** CG-23  
**Blocks:** CG-19

### Execution steps
1. Traverse if/else, empty/comment-only blocks and documented no-op policy.
2. attach branch location and suggestion.

### Deliverables
EmptyBranchRule and fixtures.

### Acceptance and test evidence
Empty/comment-only/nested vs nonempty branches.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-26 (T14) — Unsafe Type Conversion Rules

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 3 SP | **Window:** 2026-12-14 to 2026-12-16

**Blocked by:** CG-16, CG-23  
**Blocks:** CG-19

### Execution steps
1. Use compiler warnings + AST casts, supported unchecked/narrowing patterns with justified confidence.
2. resolve types where possible.

### Deliverables
UnsafeConversionRule and tests.

### Acceptance and test evidence
Unchecked/narrowing vs safe widening/checked cast; unknown type handled explicitly.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-33 (T21) — Implement Conditional & Dead Code Rules

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 5 SP | **Window:** 2026-12-14 to 2026-12-16

**Blocked by:** CG-16, CG-23  
**Blocks:** CG-19

### Execution steps
1. Map invalid boolean and unreachable compiler diagnostics.
2. bounded constant-condition/dead-code AST patterns, no duplicate ownership.

### Deliverables
Conditional and DeadCode rules/tests.

### Acceptance and test evidence
Invalid/nonboolean, after return, constant branch, normal nested cases; honest confidence.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-35 (T23) — Implement Loop Analysis Rules

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 5 SP | **Window:** 2026-12-14 to 2026-12-16

**Blocked by:** CG-23  
**Blocks:** CG-19

### Execution steps
1. Conservative constant-true/no detectable exit and induction/bound mismatch patterns.
2. account for break/return/throw, unknown control flow.

### Deliverables
Loop rules and supported pattern tests.

### Acceptance and test evidence
Detect supported suspicious patterns, avoid flagging normal termination, explicitly potential when uncertain.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-36 (T24) — Implement Missing Return & Division Rules

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 3 SP | **Window:** 2026-12-14 to 2026-12-16

**Blocked by:** CG-16, CG-23  
**Blocks:** CG-19

### Execution steps
1. Map missing-return diagnostics.
2. bounded integral / or % constant-zero analysis, distinguish floating-point semantics.
3. never evaluate submitted code.

### Deliverables
MissingReturn and Division rules/tests.

### Acceptance and test evidence
Missing/complete return; integral literal/constant zero vs nonzero and float/unknown divisor.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-44 (T32) — Implement Naming & Documentation Rules

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 3 SP | **Window:** 2026-12-14 to 2026-12-15

**Blocked by:** CG-23  
**Blocks:** CG-19

### Execution steps
1. PascalCase classes, camelCase methods/variables, appropriate UPPER_SNAKE_CASE constants.
2. documented exemptions.
3. public class/method Javadoc presence, not quality.

### Deliverables
Naming and MissingDocumentation rules/tests.

### Acceptance and test evidence
Good/bad names, constructors/overrides, public/private, Javadoc vs ordinary comments.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-43 (T31) — Implement Duplicate Code Detection

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 5 SP | **Window:** 2026-12-14 to 2026-12-16

**Blocked by:** CG-23  
**Blocks:** CG-19

### Execution steps
1. Shared tokens, ignore whitespace/comments, exact contiguous >=30 non-overlapping, bounded hashing and exact verification.
2. collapse redundant matches.

### Deliverables
DuplicateCodeRule and algorithm/test evidence.

### Acceptance and test evidence
29/30/31 tokens, overlapping/spacing/multiple copies, large input; no semantic/renamed clone claims.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-45 (T33) — Implement Complexity & Method Rules

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 5 SP | **Window:** 2026-12-14 to 2026-12-16

**Blocked by:** CG-23  
**Blocks:** CG-19

### Execution steps
1. Independent method length, formal param count, nesting depth.
2. deterministic line/count/construct semantics.
3. document switch, else-if, lambda and nested class behavior.

### Deliverables
Three rules, measurement specification and tests.

### Acceptance and test evidence
50/51 lines, 5/6 parameters, depth 3/4; comments and nested constructs; boundary evidence.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-28 (T16) — Implement Monaco Editor & Code Input

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 5 SP | **Window:** 2026-12-14 to 2026-12-15

**Blocked by:** CG-27  
**Blocks:** CG-29

### Execution steps
1. Java highlighting, line numbers, upload/paste/edit/clear/sample.
2. validate UTF-8 bytes, lines, extension and read errors.
3. keep source snapshot.

### Deliverables
Editor, validators and tests.

### Acceptance and test evidence
Valid/invalid input, empty, boundary size/lines, sample/clear/edit, read failure.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-37 (T25) — Implement Analysis Dashboard & Filters

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 5 SP | **Window:** 2026-12-14 to 2026-12-16

**Blocked by:** CG-27  
**Blocks:** CG-38

### Execution steps
1. Dashboard from immutable current snapshot.
2. total/category/severity counts, filters, zero/no-result and stale states, accessible UI.

### Deliverables
Dashboard/filter components/tests.

### Acceptance and test evidence
Counts reconcile, combined filters and reset work, stale is not current; mocked then real.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-47 (T35) — Implement Report Preview

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 3 SP | **Window:** 2026-12-14 to 2026-12-16

**Blocked by:** CG-27  
**Blocks:** CG-48

### Execution steps
1. Current immutable snapshot.
2. filename, timestamp, duration, status, limitations, summary and findings, nullable location.
3. stale prevention.

### Deliverables
Report page and reusable model/tests.

### Acceptance and test evidence
Complete/partial/failed/zero/missing-location/stale cases reconcile with response.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-17 (T05) — Implement REST APIs & Worker Management

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 5 SP | **Window:** 2026-12-14 to 2026-12-16

**Blocked by:** CG-15, CG-18  
**Blocks:** CG-19, CG-29

### Execution steps
1. Two endpoints, validate UTF-8 size, lines and filename, enforce one analysis and hard worker timeout.
2. bounded IPC, local binding, CORS, safe errors and no source logging.

### Deliverables
Controller/service, worker manager, exception mapping, MockMvc tests.

### Acceptance and test evidence
200 for analysis findings; 400/413/429/500/504 correctly handled, recovery after failure; mock and real integration.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-46 (T34) — Implement Rules Catalog

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 3 SP | **Window:** 2026-12-14 to 2026-12-17

**Blocked by:** CG-18, CG-27  
**Blocks:** CG-49, CG-52

### Execution steps
1. GET /rules metadata, four categories, stable IDs, supported patterns, severity and thresholds, loading/error.
2. mock then real registry.

### Deliverables
Rules page/client and tests.

### Acceptance and test evidence
Matches registered rules and thresholds; no unsupported claims.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-48 (T36) — Implement HTML & JSON Export

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 5 SP | **Window:** 2026-12-15 to 2026-12-17

**Blocked by:** CG-47  
**Blocks:** CG-49, CG-52

### Execution steps
1. Serialize same current snapshot.
2. escape untrusted text, no active script, safe filenames, revoke object URLs.
3. disable stale export.
4. no persistence/network.

### Deliverables
Export utilities, sample files and tests.

### Acceptance and test evidence
Valid JSON and standalone HTML, script-like text/quotes/Unicode inert, stale state blocked.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-19 (T07) — Integrate All Analyzers

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 3 SP | **Window:** 2026-12-16 to 2026-12-17

**Blocked by:** CG-17, CG-24, CG-25, CG-26, CG-33, CG-34, CG-35, CG-36, CG-43, CG-44, CG-45  
**Blocks:** CG-20, CG-30, CG-40, CG-49, CG-52

### Execution steps
1. Register production rules, align diagnostics ownership and catalog, real worker+REST smoke across categories and mixed malformed/external dependency cases.

### Deliverables
Integrated PR, coverage evidence and known limitations.

### Acceptance and test evidence
All 21 supported types represented; 22 official entries trace; no duplicate ownership; real E2E result and feature freeze 17 Dec.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-29 (T17) — Connect Editor, API & Error Highlighting

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 5 SP | **Window:** 2026-12-15 to 2026-12-17

**Blocked by:** CG-28, CG-17  
**Blocks:** CG-30, CG-38

### Execution steps
1. Typed client.
2. pending/error.
3. immutable request snapshot, reject stale/out-of-order results.
4. Monaco markers and click navigation.
5. partial/failed state and recovery.

### Deliverables
API client, hook/context, markers, integration tests.

### Acceptance and test evidence
Mock then real API; edit during request, unknown position, partial/429/504; stale result not current.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-38 (T26) — Implement Defect Details & Analysis Status UI

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 3 SP | **Window:** 2026-12-16 to 2026-12-17

**Blocked by:** CG-37, CG-29  
**Blocks:** CG-40, CG-49

### Execution steps
1. Show title, description, severity, confidence, location and fix.
2. click-to-source.
3. COMPLETE/PARTIAL/FAILED, limitations/skips and unknown location.

### Deliverables
Details and status components/tests.

### Acceptance and test evidence
All statuses, partial findings, potential confidence, stale and navigation cases.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-21 (T09) — Chapter 12 Contribution & Consolidation

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 3 SP | **Window:** 2026-12-13 to 2026-12-17

**Blocked by:** CG-31, CG-41, CG-51  
**Blocks:** CG-22

Approved allocation (Jira, 13 Dec 2026): Part A — System Test Planning & Strategy; sections 12.1–12.7.2; printed pages 355–366. Cover test plan structure, introduction and feature description, assumptions, test approach, test suite structure, test environment, execution strategy introduction, multicycle strategy and test-cycle characterization (Figure 12.1). Own drafting starts immediately; CG-31/41/51 gate consolidation only.

### Execution steps
1. Read the allocated sections privately.
2. Write own one-page English summary, 4–5 slides, references and speaker notes by 16 Dec.
3. Consolidate the four contributions into the four-page summary, chapter deck and speaker allocation by 17 Dec.

### Deliverables
Own contribution (16 Dec); four-page summary + chapter PPT + speaker allocation (17 Dec).

### Acceptance and test evidence
Accurate to book, original writing, verify page count and rehearsal; no invented content.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.
