# Test plan — draft baseline for CG-39, execution not started

Purpose: verify the approved 45 FR, 12 NFR and 22 checklist entries (21 distinct rules) on the actual local release; record measurable evidence, not just implementation claims. [RTM.csv](RTM.csv) maps all 79 rows to Jira and proposed tests; [TEST_CASES.csv](TEST_CASES.csv) lists 64 initial test scenarios within D-057 target 50–70. These are design-level scenarios, not implemented/automated or executed tests. Expand exact input, expected diagnostic IDs, confidence, locations, tools and reproducible fixtures in CG-39/CG-14 and rule tasks. Do not count a design row as passing test.

## Strategy

- Backend unit: JUnit 5, Mockito where needed; independently test each rule, parser/symbol solver, compiler diagnostic ownership, dedup and summary. MockMvc and Spring Boot tests for validation, HTTP semantics, busy/timeout and recovery. Real local worker integration tests, no submitted code execution.
- Frontend: Vitest + React Testing Library; UI input/route/filters, markers, stale state, status/limitations, report parity/escape. Mock fixtures first, real integration required for acceptance. Browser-based manual/automated E2E as appropriate, no extra framework commitment without review.
- Positive, negative, edge, boundary and integration cases. 21 rules x paired positive/negative scenarios + 22 cross-cutting cases = 64 planned. Add safe synthetic Java examples, exact assertions and supported pattern boundaries. Test correct code without assuming no style findings from other rules.
- Environment: record exact JDK, Maven, Node/package manager, OS, hardware, commit, start command, tool versions and worker startup cost. Windows/Linux portability target; record actual coverage and gaps. 1,000 lines <=5s target, 10s hard timeout, 128 KiB, 5,000 lines, one concurrent analysis. No code execution/annotation processing, no raw source persistence or external traffic. No fake performance samples.

## Responsibilities

M3/CG-39 owns plan and RTM; each rule owner implements unit tests; M2/CG-30 variable/input integration; M4/CG-52 quality/report integration; M3/CG-40 system test, CG-42 execution report; M1 owns release decision CG-22. Review pairs in CONTRIBUTING. Use actual CI links, sanitized logs, artifact paths and issue references; no private records in public repo.

## Entry / exit

Entry: approved/frozen contracts, integrated candidate, actual build/test commands, test fixtures, environment documented. Exit: required acceptance tests pass, no open critical/high release defects, all official coverage traced, actual limitations disclosed, security and resource gates verified, independent clean start, release evidence reviewed. If an environment or unsupported analysis case prevents validation, record it as NOT RUN/SKIPPED/FAIL as appropriate and escalate. No unapproved scope reduction, no misleading coverage or fabricated test data.

## Test result protocol

Record test ID, expected/actual, PASS/FAIL/SKIPPED/NOT RUN, date, environment, commit, command, evidence and related bug. Retest and link fix PR. Update RTM with actual evidence and real status, not just a target. The final report template is [TEST_EXECUTION_TEMPLATE.md](TEST_EXECUTION_TEMPLATE.md).
