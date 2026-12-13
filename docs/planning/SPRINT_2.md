# Sprint 2 — Testing, Documentation & Submission (CG-3)

Run real system tests, finalize actual documentation and demo, candidate 19 Dec; submission 20 Dec 23:59 Cairo.

9 tasks / 24 SP. Ordered by audited Jira rank; completion dependencies are listed below.

## CG-30 (T18) — Variable & Workspace Integration Testing

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 3 SP | **Window:** 2026-12-16 to 2026-12-18

**Blocked by:** CG-19, CG-29  
**Blocks:** CG-32, CG-40

### Execution steps
1. Run real variable/input/editor tests, mixed fixtures, bounds and stale behavior.
2. log failures, fix owned defects and link evidence.

### Deliverables
JUnit/Vitest and real integration evidence.

### Acceptance and test evidence
Supported tests pass or failures escalated; actual evidence linked to RTM.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-52 (T40) — Maintainability & Report Integration Tests

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 2 SP | **Window:** 2026-12-16 to 2026-12-18

**Blocked by:** CG-19, CG-46, CG-48  
**Blocks:** CG-40

### Execution steps
1. Real maintenance boundary and catalog checks, HTML/JSON parity, escaping, stale result prevention and offline export.
2. log evidence.

### Deliverables
Tests, export fixtures and actual evidence.

### Acceptance and test evidence
29/30, 50/51, 5/6, 3/4; injection, JSON parse, stale; escalate failures.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-40 (T28) — Execute End-to-End & System Testing

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 5 SP | **Window:** 2026-12-17 to 2026-12-19

**Blocked by:** CG-19, CG-30, CG-38, CG-39, CG-52  
**Blocks:** CG-42

### Execution steps
1. Real integrated acceptance: all categories, inputs, filters, export, limits, concurrency, timeout/recovery, missing deps, privacy/no execution.
2. benchmark 1000 lines.
3. log/retest defects.

### Deliverables
Actual execution evidence, bug issues, performance and release verdict.

### Acceptance and test evidence
Required tests pass or failures escalated; zero open critical/high release bugs; OS and measured performance gaps recorded.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-42 (T30) — Prepare Test Execution Report

**Owner:** M3 | **Reviewer:** M1 | **Estimate:** 2 SP | **Window:** 2026-12-18 to 2026-12-19

**Blocked by:** CG-40  
**Blocks:** CG-50

### Execution steps
1. Record actual IDs/environment, expected/actual results, pass/fail/skipped, defects/retests.
2. update RTM.
3. summarize performance/limits.

### Deliverables
Test execution report and final RTM.

### Acceptance and test evidence
Counts reconcile with logs, no false pass evidence, reviewer confirms recommendation.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-20 (T08) — Architecture Documentation & README

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 2 SP | **Window:** 2026-12-13 to 2026-12-19

**Blocked by:** CG-19  
**Blocks:** CG-22

### Execution steps
1. Draft early.
2. finalize architecture/component/deployment diagrams, trust boundaries, constraints, versioned tools, run/test commands and actual limitations.

### Deliverables
Editable diagrams + exports, README and design section.

### Acceptance and test evidence
Match actual modules/endpoints, no fictional features; peer verifies clean checkout startup.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-32 (T20) — Variable Analysis & UI Documentation

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 2 SP | **Window:** 2026-12-13 to 2026-12-19

**Blocked by:** CG-30  
**Blocks:** CG-22

### Execution steps
1. Draft supported and excluded variable cases, input validation and stale behavior.
2. use case and UI flow, actual screenshots and evidence.

### Deliverables
Variable/UI docs, editable use case and flow.

### Acceptance and test evidence
Matches release and tested behavior; no invented capability; reviewer checks.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-49 (T37) — Prepare User Guide & Design Documentation

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 3 SP | **Window:** 2026-12-13 to 2026-12-19

**Blocked by:** CG-19, CG-38, CG-46, CG-48  
**Blocks:** CG-50

### Execution steps
1. Draft user guide, class/sequence/activity diagrams, actual limitations and screenshots.
2. coordinate Amr/Sayed sections.
3. consolidate from candidate.

### Deliverables
Editable UML/export and detailed user/design docs.

### Acceptance and test evidence
Matches actual system, diagrams and tested workflow; no fictional screens.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-50 (T38) — Prepare Project Presentation & Demo Video

**Owner:** M4 | **Reviewer:** M2 | **Estimate:** 3 SP | **Window:** 2026-12-18 to 2026-12-19

**Blocked by:** CG-42, CG-49  
**Blocks:** CG-22

### Execution steps
1. Separate project slides, demo script, actual release recording covering inputs, all four categories, partial, filters, exports, limitations and tests.

### Deliverables
Project PPT, demo script/video, commit reference.

### Acceptance and test evidence
Replay actual video; reconcile claims/test counts with T30, no mock portrayed as real.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-22 (T10) — Final Release & Submission

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 2 SP | **Window:** 2026-12-19 to 2026-12-20

**Blocked by:** CG-20, CG-21, CG-32, CG-50  
**Blocks:** None

### Execution steps
1. Verify RC commit and acceptance report.
2. collect six deliverables, tag release, verify playback/files, authorized Moodle upload, receipt and discussion roles.

### Deliverables
Release tag, submission files and private receipt.

### Acceptance and test evidence
No unresolved release-critical bugs or unapproved omissions; source builds; submit before 20 Dec 23:59; all five attend 21 Dec.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.
