# CG-49 user/design documentation evidence

Date: 19 Dec 2026 (Africa/Cairo)

Issue: CG-49 / T37

Branch: `docs/cg-49-user-guide`

Base: `b35af716a7e32d048d048a029f2f7e53a5915308` (`origin/main` after CG-52 merge)

This is actual local evidence for the documentation work. It is not a Jira export, CI receipt or claim of acceptance. Live Jira was checked before work: CG-49 was To Do and its four hard blockers CG-19, CG-38, CG-46 and CG-48 were Done; each prerequisite implementation was also present in merged `main` history.

## Environment and clean-start verification

The task used a newly created Git worktree with no prior `target`, `node_modules` or `dist` directories.

| Item | Observed value |
|---|---|
| OS | Windows 11 host |
| JDK executable | Temurin 21.0.13.1 |
| Initial `JAVA_HOME` | Temurin 17.0.21 (incorrect for this project) |
| Corrected build-only `JAVA_HOME` | Temurin 21.0.13.1 |
| Node/npm | 22.15.0 / 10.9.2 |
| Required Node | 22.22.0 or newer |
| Python | 3.10.0 (`python`; the `py` launcher was absent) |

The first clean backend command, `backend\mvnw.cmd -B -ntp clean verify`, exited 1 at the Maven Enforcer gate because `JAVA_HOME` still pointed to JDK 17 even though `java` on `PATH` was JDK 21. No tests ran. After setting `JAVA_HOME` to the installed JDK 21 for that process only, the same command exited 0.

This observed failure is documented in the user guide because it is a reproducible clean-start pitfall, not hidden as a passing attempt.

## Commands and results

| Command | Exit | Actual result |
|---|---:|---|
| `python scripts/validate_baseline.py` | 0 | PASS: 60 decisions, 40 tasks, 70 DAG links, 138 SP, 45 FR + 12 NFR + 22 checklist rows, 64 planned scenarios |
| `backend\mvnw.cmd -B -ntp clean verify` with JDK 17 `JAVA_HOME` | 1 | Enforcer rejected Java 17 before tests |
| same Maven command with process-local JDK 21 `JAVA_HOME` | 0 | BUILD SUCCESS in 3:48; 592 tests across core, worker, API and packaged integrations; 0 failed/error/skipped |
| `npm ci` | 0 | 127 packages installed; engine warning because local Node 22.15.0 is below 22.22.0; npm reported 2 audit findings |
| `npm run lint` | 0 | oxlint passed |
| `npm test` | 0 | 15 files, 178 tests passed |
| `npm run build` | 0 | TypeScript + Vite production build passed; Vite reported the existing large-chunk warning |

The first sandboxed frontend test/build invocation could not create normal Vite/TypeScript cache directories in the attached worktree and exited 1 with `EPERM`; rerunning with worktree write permission produced the results above. This was an execution-environment restriction, not a product test failure.

Local frontend results are useful walkthrough evidence but are not treated as target-environment release evidence because the installed Node version is below the declared minimum. GitHub CI uses the repository `.nvmrc` and remains the required PR gate.

## Integrated application walkthrough

The packaged API jar was started with JDK 21 and its adjacent `api/target/worker/lib`. The first start attempt found port 8080 occupied by a pre-existing CodeGuard API process; after identifying and stopping only that verified process, the current clean build started on `127.0.0.1:8080`. `npm run dev` started Vite 8.4.2 on `http://localhost:5173`.

Using the live UI and its built-in synthetic `Sample.java`:

1. Editor validation accepted 23 lines / 0.6 KiB.
2. The real API/worker returned `COMPLETE`, 9 findings, and 21 of 21 executed rules.
3. The observed summary was 0 critical, 1 high, 2 medium and 6 low; categories were 0 syntax, 2 variable, 2 logic and 5 quality.
4. Dashboard filters and details opened the `LOG-07` division-by-zero finding and displayed its line, description and suggested fix.
5. Rules loaded from `GET /api/v1/rules`; the rendered table contained exactly 21 rows.
6. Reports showed the same analysis metadata, findings and 21 rule statuses. Both HTML and JSON download controls were invoked from the current result. Export contents/escaping are covered by the merged CG-52 comparisons and committed synthetic artifacts; this run did not substitute newly downloaded files for that evidence.
7. Editing the file name to `bad.txt` cleared the prior result, disabled Analyze and displayed the expected plain-`.java` validation message.

## Real screenshot artifacts

All screenshots are browser captures from the running integrated application; no fixture result or edited mock screen was used.

| Artifact | State shown |
|---|---|
| `docs/user-guide/img/01-editor-complete.jpg` | Built-in synthetic sample and complete result |
| `docs/user-guide/img/02-dashboard-details.jpg` | Selected `LOG-07` details and suggested fix |
| `docs/user-guide/img/03-rules-catalog.jpg` | API-backed v1 catalog |
| `docs/user-guide/img/04-reports-export.jpg` | Current report preview and enabled export controls |
| `docs/user-guide/img/05-invalid-file-name.jpg` | Actual invalid filename and disabled Analyze state |

## Diagram and documentation verification

- Class and sequence labels were compared with current frontend functions and Java declarations, including package-private API collaborators.
- Request/error/status semantics were checked against the frozen contract and implementations, not inferred from screenshots.
- The activity path includes stale-result invalidation from `AnalysisProvider` and current-result export behavior from `ReportsPage`/`report.ts`.
- New documentation links are validated by the repository baseline/link checks before handoff.
- Mermaid SVG exports are generated from the committed `.mmd` sources using Mermaid CLI 12.x and the existing CG-20 configuration.

## Limitations and handoff

- Node 22.15.0 is below the required 22.22.0; use required CI or a compliant local Node for release-signoff reproduction.
- The browser automation download-event watcher expired during one attempt. Direct HTML/JSON controls were subsequently invoked, while byte-for-byte export validation remains the already merged CG-52 evidence.
- CG-49 is implemented and locally verified only after this change; it is not accepted, merged or Done. Required PR checks and reviewer handoff remain outstanding.
- No Jira status or comment was changed by this work.
