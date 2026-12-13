# Jira backlog — execution baseline

This is a public-safe condensed snapshot of the approved task descriptions and actual Jira structure, not a substitute for live status. All 40 task keys and 70 actual Blocks links were verified after removal of CG-4–CG-12 on 13 December 2026. The team must consult the live CG project for updates, review comments, exact descriptions and current blockers. No Jira account IDs, emails or private project URLs are stored here. The owner supplies access privately. Topic labels e01–e12 refer to the former workstream classification; the only parents are CG-1/2/3. Story points are relative estimates, not hours.

Roles: M1 (Amr) is Team Leader & Core Backend Developer and keeps all ten M1 tasks below; M2–M4 as in CONTRIBUTING. Jira sync 13 Dec 2026: CG-13 and CG-14 Done; all other tasks To Do. Chapter 12 section/page allocation for CG-21/31/41/51 is in [CHAPTER_12_PLAN](../delivery/CHAPTER_12_PLAN.md); task titles are unchanged in Jira and the allocation supersedes them.

Start immediately on independent chapter contributions CG-31/41/51 (and CG-21's own part). Draft/mock work can begin early where documented; completion gates are real Jira Blocks links. Never mark Done on mocks or fabricated tests. Dates are Cairo, 2026. Primary reviewer M1→M3, M2→M4, M3→M1, M4→M2; peer review is recommended; required CI checks gate every merge (A-055a).

| Rank | Jira | Sprint | Owner | SP | Start | Due | Blocked by | Task |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | CG-13 | 0 | M1 | 2 | 2026-12-13 | 2026-12-13 | None | Initialize Monorepo & CI |
| 2 | CG-14 | 0 | M1 | 3 | 2026-12-13 | 2026-12-13 | CG-13 | Define Shared Models & API Contracts |
| 3 | CG-23 | 0 | M2 | 5 | 2026-12-13 | 2026-12-14 | CG-14 | Shared AST Parser & Symbol Resolver |
| 4 | CG-27 | 0 | M2 | 3 | 2026-12-13 | 2026-12-14 | CG-14 | Initialize React UI & Routing |
| 5 | CG-31 | 1 | M2 | 2 | 2026-12-13 | 2026-12-16 | None | Chapter 12 Contribution — Test Environment & Execution |
| 6 | CG-41 | 1 | M3 | 2 | 2026-12-13 | 2026-12-16 | None | Chapter 12 Contribution — Estimation & Scheduling |
| 7 | CG-51 | 1 | M4 | 2 | 2026-12-13 | 2026-12-16 | None | Chapter 12 Contribution — Test Automation & Tools |
| 8 | CG-15 | 1 | M1 | 5 | 2026-12-13 | 2026-12-14 | CG-14 | Build Isolated JVM Worker Prototype |
| 9 | CG-16 | 1 | M1 | 5 | 2026-12-13 | 2026-12-15 | CG-14 | Implement Compiler Analyzer & Syntax Rules |
| 10 | CG-39 | 1 | M3 | 3 | 2026-12-13 | 2026-12-15 | CG-14 | Prepare Test Plan, RTM & Test Samples |
| 11 | CG-18 | 1 | M1 | 5 | 2026-12-14 | 2026-12-15 | CG-16, CG-23 | Implement Analysis Engine & Aggregation |
| 12 | CG-24 | 1 | M2 | 3 | 2026-12-14 | 2026-12-15 | CG-23 | Unused Variable Detection |
| 13 | CG-25 | 1 | M2 | 3 | 2026-12-14 | 2026-12-15 | CG-16 | Map Variable Compiler Diagnostics |
| 14 | CG-34 | 1 | M3 | 2 | 2026-12-14 | 2026-12-15 | CG-23 | Implement Empty Branch Detection |
| 15 | CG-26 | 1 | M2 | 3 | 2026-12-14 | 2026-12-16 | CG-16, CG-23 | Unsafe Type Conversion Rules |
| 16 | CG-33 | 1 | M3 | 5 | 2026-12-14 | 2026-12-16 | CG-16, CG-23 | Implement Conditional & Dead Code Rules |
| 17 | CG-35 | 1 | M3 | 5 | 2026-12-14 | 2026-12-16 | CG-23 | Implement Loop Analysis Rules |
| 18 | CG-36 | 1 | M3 | 3 | 2026-12-14 | 2026-12-16 | CG-16, CG-23 | Implement Missing Return & Division Rules |
| 19 | CG-44 | 1 | M4 | 3 | 2026-12-14 | 2026-12-15 | CG-23 | Implement Naming & Documentation Rules |
| 20 | CG-43 | 1 | M4 | 5 | 2026-12-14 | 2026-12-16 | CG-23 | Implement Duplicate Code Detection |
| 21 | CG-45 | 1 | M4 | 5 | 2026-12-14 | 2026-12-16 | CG-23 | Implement Complexity & Method Rules |
| 22 | CG-28 | 1 | M2 | 5 | 2026-12-14 | 2026-12-15 | CG-27 | Implement Monaco Editor & Code Input |
| 23 | CG-37 | 1 | M3 | 5 | 2026-12-14 | 2026-12-16 | CG-27 | Implement Analysis Dashboard & Filters |
| 24 | CG-47 | 1 | M4 | 3 | 2026-12-14 | 2026-12-16 | CG-27 | Implement Report Preview |
| 25 | CG-17 | 1 | M1 | 5 | 2026-12-14 | 2026-12-16 | CG-15, CG-18 | Implement REST APIs & Worker Management |
| 26 | CG-46 | 1 | M4 | 3 | 2026-12-14 | 2026-12-17 | CG-18, CG-27 | Implement Rules Catalog |
| 27 | CG-48 | 1 | M4 | 5 | 2026-12-15 | 2026-12-17 | CG-47 | Implement HTML & JSON Export |
| 28 | CG-19 | 1 | M1 | 3 | 2026-12-16 | 2026-12-17 | CG-17, CG-24, CG-25, CG-26, CG-33, CG-34, CG-35, CG-36, CG-43, CG-44, CG-45 | Integrate All Analyzers |
| 29 | CG-29 | 1 | M2 | 5 | 2026-12-15 | 2026-12-17 | CG-28, CG-17 | Connect Editor, API & Error Highlighting |
| 30 | CG-38 | 1 | M3 | 3 | 2026-12-16 | 2026-12-17 | CG-37, CG-29 | Implement Defect Details & Analysis Status UI |
| 31 | CG-21 | 1 | M1 | 3 | 2026-12-13 | 2026-12-17 | CG-31, CG-41, CG-51 | Chapter 12 Contribution & Consolidation |
| 32 | CG-30 | 2 | M2 | 3 | 2026-12-16 | 2026-12-18 | CG-19, CG-29 | Variable & Workspace Integration Testing |
| 33 | CG-52 | 2 | M4 | 2 | 2026-12-16 | 2026-12-18 | CG-19, CG-46, CG-48 | Maintainability & Report Integration Tests |
| 34 | CG-40 | 2 | M3 | 5 | 2026-12-17 | 2026-12-19 | CG-19, CG-30, CG-38, CG-39, CG-52 | Execute End-to-End & System Testing |
| 35 | CG-42 | 2 | M3 | 2 | 2026-12-18 | 2026-12-19 | CG-40 | Prepare Test Execution Report |
| 36 | CG-20 | 2 | M1 | 2 | 2026-12-13 | 2026-12-19 | CG-19 | Architecture Documentation & README |
| 37 | CG-32 | 2 | M2 | 2 | 2026-12-13 | 2026-12-19 | CG-30 | Variable Analysis & UI Documentation |
| 38 | CG-49 | 2 | M4 | 3 | 2026-12-13 | 2026-12-19 | CG-19, CG-38, CG-46, CG-48 | Prepare User Guide & Design Documentation |
| 39 | CG-50 | 2 | M4 | 3 | 2026-12-18 | 2026-12-19 | CG-42, CG-49 | Prepare Project Presentation & Demo Video |
| 40 | CG-22 | 2 | M1 | 2 | 2026-12-19 | 2026-12-20 | CG-20, CG-21, CG-32, CG-50 | Final Release & Submission |

Detailed [Sprint 0](SPRINT_0.md), [Sprint 1](SPRINT_1.md), [Sprint 2](SPRINT_2.md), and [machine-readable snapshot](backlog.json).
