# Project status — baseline snapshot

Snapshot: planning baseline after verified Jira cleanup, 13 December 2026 (Cairo). This is not a live tracker. Update via reviewed PR after implementation and verified evidence; live Jira is the status authority.

| Area | State | Evidence / next gate |
|---|---|---|
| Planning, scope, architecture decisions | Approved | D-001–D-060 plus operational amendments |
| Jira structure | Verified | 3 Workstreams CG-1/2/3, 40 tasks, 70 unique dependency links, 0 cycles/rank violations, 40 assignees/due dates |
| GitHub | Verified: PUBLIC `Amr-Heibaa/codeguard` (canonical), default branch `main` | Ruleset `main-ci-and-integrity` (A-055a): PR required, 0 approvals, threads resolved, no bypass; required checks `validate-baseline`, `backend`, `frontend` |
| Source structure | Scaffold merged (CG-13, PRs #2/#3) | Maven api/core/worker + React/Vite with smoke tests; no features |
| Actual source implementation | Not implemented in this package | Do not infer progress from documentation |
| API/IPC/rule IDs | Contract v1 frozen (CG-14, PR #4 merged; Jira Done) | Java records + TS types + shared fixtures with parity tests; owner acknowledgment in Jira CG-14 |
| Rule tests, E2E, performance, security | Not run | CG-13 onward; no claimed pass rate |
| Chapter 12 | Allocation approved (13 Dec, matches Jira) | A 12.1–12.7.2 (CG-21), B 12.7.3–12.7.6 (CG-31), C 12.8–12.9 (CG-41), D 12.10–12.16 (CG-51); parts due 16 Dec, consolidation 17 Dec; see CHAPTER_12_PLAN |
| Release/submission | CG-22: release `main` @ `04f0108` verified on a clean Windows clone (verify green, 58/64 API cases PASS, 6 UI cases covered by green Vitest), six deliverables packaged with SHA-256 manifest (20 Dec) | Moodle upload + private receipt, CG-21/CG-50 Done in Jira, CG-22 review/merge, then tag; see `docs/delivery/CG-22_RELEASE_EVIDENCE.md` |

Roles: M1 (Amr) is Team Leader & Core Backend Developer and keeps all ten M1 tasks. Jira (13 Dec): CG-13 and CG-14 Done, 38 To Do. Ready without predecessor links: CG-31 (M2), CG-41 (M3), CG-51 (M4); CG-15/16/23/27/39 are unblocked by CG-14, subject to actual access/materials and current Jira. The remaining task owners may prepare drafts/mocks where allowed. Four active members, one registered fifth member without assigned implementation; all must attend/participate in university discussion.

## Updating this file

State date, issue, branch/PR/commit, actual tested/verified state, blockers, outstanding decisions and next task. Do not mark implementation 100% just because tasks have descriptions. This initial package does not create a repository or change Jira.
