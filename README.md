# CodeGuard

**Automated Java Code Quality Checker** | SWE314: Software Quality Assurance & Evolution | Java 21 + Spring Boot + React/TypeScript

> **Status (19 Dec 2026):** integrated on `main` after CG-19. The API, worker and all 21 catalog rules run end to end and are tested through the packaged jar; the four UI pages call the real API. Release candidate and submission are CG-22. Live Jira is the status authority.

CodeGuard analyzes one Java source file using static analysis, not execution. It reports supported syntax, variable, logic and maintainability defects, locations, severity, confidence and rule-based suggestions. It displays limitations and partial results and exports HTML/JSON. Local-only, no accounts, database, external AI or dependency downloads for submitted code.

## Start here (human or AI agent)

1. Read [AGENTS.md](AGENTS.md) and [PROJECT_STATUS.md](PROJECT_STATUS.md).
2. Read [approved decisions](docs/decisions/DECISIONS.md), [specification](docs/SPECIFICATION.md), [assignment obligations](docs/requirements/ASSIGNMENT.md).
3. Read the [user guide](docs/user-guide/USER_GUIDE.md), [detailed design documentation](docs/design/DESIGN_DOCUMENTATION.md), [architecture](docs/architecture/ARCHITECTURE.md), [API contract v1](docs/architecture/API_CONTRACT.md) and [rule catalog](docs/architecture/RULE_CATALOG.md). Variable rules and the editor: [docs/guides/VARIABLE_ANALYSIS_AND_EDITOR.md](docs/guides/VARIABLE_ANALYSIS_AND_EDITOR.md). Contract v1 and rule IDs are frozen (CG-14); changes need a decision change.
4. Find your Jira issue in [Backlog](docs/planning/BACKLOG.md), [Sprint 0](docs/planning/SPRINT_0.md), [Sprint 1](docs/planning/SPRINT_1.md) or [Sprint 2](docs/planning/SPRINT_2.md). Verify live Jira status, owner and dependencies privately. Do not work on another member's task uninvited.
5. Read [CONTRIBUTING.md](CONTRIBUTING.md), [security](SECURITY.md), [test plan](docs/testing/TEST_PLAN.md) and [traceability](docs/testing/RTM.csv). Use a task branch; PR only to main after CI passes (approval recommended, not required).

## Architecture

Local layered monolith: React SPA → REST JSON → Spring Boot API (`127.0.0.1:8080`) → one short-lived worker JVM per analysis (javac `parse`/`analyze` + one JavaParser AST + 21 rules). No database, login, remote AI, network services or execution of submitted code. Diagrams (editable Mermaid + SVG export), components, trust boundaries, request flow, constraints and limitations: [docs/architecture/ARCHITECTURE.md](docs/architecture/ARCHITECTURE.md).

```text
codeguard/
  backend/                 Maven multi-module (wrapper only), Java 21
    api/                   Spring Boot REST API + WorkerManager   (backend/api/README.md)
    analyzer-core/         contract DTOs, javac, AST, 21 rules, engine
    analyzer-worker/       WorkerLauncher (used by api) + WorkerMain (child JVM)
  frontend/                React 19 + TypeScript + Vite, Monaco, four routes (frontend/README.md)
  docs/                    specification, decisions, architecture (+ diagrams/), guides, planning, testing, delivery
  samples/                 synthetic Java inputs with exact expected findings (SampleFixturesTest)
  presentations/           Chapter 12 deliverables
  scripts/                 validate_baseline.py (planning artifacts)
  .github/workflows/       ci.yml (backend, frontend), baseline-validation.yml
```

## Prerequisites (pinned)

| Tool | Version | Notes |
|---|---|---|
| JDK | 21 (`[21,22)`, enforced) | `JAVA_HOME` must point to it; the worker runs on the same JDK. CI: Temurin 21 |
| Maven | 3.10.3 via `backend/mvnw` | No Maven install needed; the wrapper downloads and checksums it |
| Node.js | 22.22 or later (`engines`, needed by react-router 8) | CI uses `frontend/.nvmrc` (22) |
| Spring Boot | 3.5.16 | `backend/pom.xml` |
| React / Vite / TypeScript / Vitest | 19.3.1 / 8.4.2 / 7.0.2 / 5.1.2 | exact versions in `frontend/package.json` and `package-lock.json` |

The first build downloads the pinned build dependencies; running the app needs no network.

## Build, test and run (from a clean clone)

```bash
git clone https://github.com/Amr-Heibaa/codeguard.git && cd codeguard

# Backend: compile, unit and integration tests (starts real worker JVMs and the packaged jar)
cd backend && ./mvnw -B verify          # Windows: mvnw.cmd -B verify

# Frontend: install from the lock file, lint, test, type-check and build
cd ../frontend && npm ci && npm run lint && npm test && npm run build
```

Run the app in two terminals, from the repository root:

```bash
java -jar backend/api/target/api-0.1.0-SNAPSHOT.jar   # API on http://127.0.0.1:8080 (keep worker/lib/ next to the jar)
cd frontend && npm run dev                             # UI on http://localhost:5173
```

Quick API check: `curl -s http://127.0.0.1:8080/api/v1/rules` returns the 21-rule catalog. Serve the UI with the Vite dev server on port 5173: CORS allows only that origin, so `npm run preview` (port 4173) cannot call the API.

## Constraints and limitations

One `.java` file, 128 KiB UTF-8, 5,000 lines; one analysis at a time (429 otherwise); worker killed at 10 s (504). Static analysis only: javac `parse`/`analyze` with `-proc:none`, never `generate()`; symbols are resolved against the file and the JDK only. The worker process limits resources but is not a security sandbox. Full list: [Known limitations](docs/architecture/ARCHITECTURE.md#known-limitations) and [SECURITY.md](SECURITY.md).

## Milestones (Cairo, 2026)

| Sprint | Target | Work items |
|---|---|---:|
| CG-1 — Foundation & Contracts | 13–14 Dec; contract gate 13 Dec | 4 |
| CG-2 — Core Implementation & Chapter 12 | 14–17 Dec; feature freeze 17 Dec | 27 |
| CG-3 — Testing, Documentation & Submission | 18–20 Dec; RC 19 Dec | 9 |

Official submission: 20 Dec 2026 23:59; on-campus discussion 21 Dec. See [delivery checklist](docs/delivery/RELEASE_CHECKLIST.md).

## Bootstrap validation

If Python 3 is available, run `python scripts/validate_baseline.py` (Windows: `py -3 scripts/validate_baseline.py`). This checks planning artifacts only, not Java/React implementation. Verify real application tests after CG-13. Public repository; do not commit secrets, real user data, university materials or private evidence. No license selected; see [SECURITY.md](SECURITY.md).
