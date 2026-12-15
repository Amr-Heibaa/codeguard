# CodeGuard

**Automated Java Code Quality Checker** | SWE314: Software Quality Assurance & Evolution | Java 21 + Spring Boot + React/TypeScript

> **Status: planning/bootstrap baseline, not an implemented application.** Jira planning is complete (3 Sprint Workstreams, 40 tasks, 70 dependency links, 138 estimated SP). Actual software, dependency locks, runnable builds and test evidence must be produced by the assigned tasks. Do not advertise a functioning analyzer yet.

CodeGuard analyzes one Java source file using static analysis, not execution. It reports supported syntax, variable, logic and maintainability defects, locations, severity, confidence and rule-based suggestions. It displays limitations and partial results and exports HTML/JSON. Local-only, no accounts, database, external AI or dependency downloads for submitted code.

## Start here (human or AI agent)

1. Read [AGENTS.md](AGENTS.md) and [PROJECT_STATUS.md](PROJECT_STATUS.md).
2. Read [approved decisions](docs/decisions/DECISIONS.md), [specification](docs/SPECIFICATION.md), [assignment obligations](docs/requirements/ASSIGNMENT.md).
3. Read [architecture](docs/architecture/ARCHITECTURE.md), [API contract v1](docs/architecture/API_CONTRACT.md), [rule catalog](docs/architecture/RULE_CATALOG.md). Contract v1 and rule IDs are frozen (CG-14); changes need a decision change.
4. Find your Jira issue in [Backlog](docs/planning/BACKLOG.md), [Sprint 0](docs/planning/SPRINT_0.md), [Sprint 1](docs/planning/SPRINT_1.md) or [Sprint 2](docs/planning/SPRINT_2.md). Verify live Jira status, owner and dependencies privately. Do not work on another member's task uninvited.
5. Read [CONTRIBUTING.md](CONTRIBUTING.md), [security](SECURITY.md), [test plan](docs/testing/TEST_PLAN.md) and [traceability](docs/testing/RTM.csv). Use a task branch; PR only to main after CI passes (approval recommended, not required).

## Planned repository structure

```text
codeguard/
  AGENTS.md / CLAUDE.md / README.md / PROJECT_STATUS.md
  CONTRIBUTING.md / SECURITY.md
  backend/
    api/                 Spring Boot, REST and worker supervision
    analyzer-core/       compiler, AST, rules, aggregation and DTOs
    analyzer-worker/     isolated local JVM entrypoint and IPC
  frontend/              React + TS + Vite, Monaco, dashboard, reports
  docs/
    SPECIFICATION.md
    requirements/ decisions/ architecture/
    planning/ testing/ delivery/ templates/
  samples/               synthetic Java examples
  presentations/         team-authored deliverables (private if needed)
  scripts/               bootstrap validation
  .github/               PR template, AI instructions, docs validation
```

## Build and test (CG-13 scaffold)

Prerequisites: JDK 21 (`JAVA_HOME` must point to it; the build enforces `[21,22)`) and Node `^20.19.0 || >=22.12.0` (CI uses 22, see `frontend/.nvmrc`). Maven is not required; use the wrapper (Maven 3.10.3).

```bash
cd backend && ./mvnw -B verify          # Windows: mvnw.cmd -B verify
java -jar backend/api/target/api-0.1.0-SNAPSHOT.jar   # REST API on http://127.0.0.1:8080, see backend/api/README.md
cd frontend && npm ci && npm run lint && npm test && npm run build
cd frontend && npm run dev              # local dev server
```

Stack pinned by CG-13: Spring Boot 3.5.16, React 19.3.1, Vite 8.4.2, TypeScript 7.0.2, Vitest 5.1.2 (exact versions in `package.json` and `package-lock.json`). CI (`.github/workflows/ci.yml`) runs both builds on every PR to `main`. The scaffold has no analysis features yet; contracts are frozen in CG-14 and features follow in later tasks.

## Milestones (Cairo, 2026)

| Sprint | Target | Work items |
|---|---|---:|
| CG-1 — Foundation & Contracts | 13–14 Dec; contract gate 13 Dec | 4 |
| CG-2 — Core Implementation & Chapter 12 | 14–17 Dec; feature freeze 17 Dec | 27 |
| CG-3 — Testing, Documentation & Submission | 18–20 Dec; RC 19 Dec | 9 |

Official submission: 20 Dec 2026 23:59; on-campus discussion 21 Dec. See [delivery checklist](docs/delivery/RELEASE_CHECKLIST.md).

## Bootstrap validation

If Python 3 is available, run `python scripts/validate_baseline.py` (Windows: `py -3 scripts/validate_baseline.py`). This checks planning artifacts only, not Java/React implementation. Verify real application tests after CG-13. Public repository; do not commit secrets, real user data, university materials or private evidence. No license selected; see [SECURITY.md](SECURITY.md).
