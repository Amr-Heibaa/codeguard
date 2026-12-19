# System architecture

Describes the integrated system on `main` after CG-19 (PR #36, all 21 rules registered). D-007 and D-033–D-050 govern. Diagrams are in [`diagrams/`](diagrams/): each `.mmd` file is the editable Mermaid source and the `.svg` next to it is its export. Detail per area: [user guide](../user-guide/USER_GUIDE.md), [detailed design and UML views](../design/DESIGN_DOCUMENTATION.md), [API contract v1](API_CONTRACT.md), [analysis engine](ANALYSIS_ENGINE.md), [compiler analyzer](COMPILER_ANALYZER.md), [AST interface](AST_INTERFACE.md), [rule catalog](RULE_CATALOG.md), [api](../../backend/api/README.md), [worker](../../backend/analyzer-worker/README.md), [frontend](../../frontend/README.md).

## System

A layered modular monolith on one computer: a React single-page app talks JSON REST to one Spring Boot API; the API runs each analysis in a fresh local JVM worker that holds the analyzer-core library. Not microservices, no database, no login, no remote AI or network service, and submitted code is never executed.

![System context](diagrams/system.svg)

## Components

![Components by module](diagrams/component.svg)

| Module | Package / path | Main types | Responsibility |
|---|---|---|---|
| `backend/api` | `com.codeguard.api` | `AnalysisController`, `WorkerManager`, `ApiExceptionHandler`, `ContainerErrorController`, `ApiConfig` | `POST /api/v1/analyses`, `GET /api/v1/rules`; body cap and strict JSON; one analysis at a time (fail closed); worker outcome → HTTP status; loopback binding and CORS |
| `backend/analyzer-worker` | `com.codeguard.worker` | `WorkerLauncher`, `WorkerMain` | Launcher (used by the API): fixed command, cleared environment, private temp dir, capped pipes, 10 s kill. Main (child JVM): read one request from stdin, re-validate, run the engine, write one response |
| `backend/analyzer-core` | `com.codeguard.core.contract` | DTO records, `RequestValidator`, `RuleCatalog` | Frozen v1 contract (CG-14) shared by API and worker |
| | `core.engine` | `AnalysisEngine`, `RuleRegistry`, `DefectAggregator`, `SummaryGenerator` | javac once, one AST, every rule in catalog order; statuses, dedup, summary, limitations |
| | `core.compiler` | `CompilerAnalyzer`, `DiagnosticOwnership`, `CompilerDiagnosticRule` | In-memory `JavacTask.parse()/analyze()`; maps javac codes to SYN-01..03 and VAR-02..04 |
| | `core.ast` | `AstParser`, `SymbolResolver`, `SharedAnalysisContext`, `SourceLocations` | One JavaParser AST per request, JDK-only symbol resolution, 1-based UTF-16 locations |
| | `core.rules` | 15 rule classes | AST rules for variables, logic and maintainability |
| `frontend` | `src/` | pages, `AnalysisProvider`/`useAnalysis()`, `services/api.ts`, `lib/report.ts` | Four routes (`/`, `/dashboard`, `/rules`, `/reports`); one frozen result per input snapshot; local HTML/JSON export with escaped text |

Dependency direction: api → worker (launcher) → core; core has no Spring or frontend dependency; the frontend uses the TypeScript copy of the contract (`frontend/src/types/contract.ts`), kept equal to the Java records by fixture parity tests.

## Deployment

![Local deployment](diagrams/deployment.svg)

Three local processes: the Vite dev server (Node), the API (`java -jar`, JDK 21) and, during an analysis only, one worker JVM started by the API with the same `java`. The API binds to `127.0.0.1:8080` in code; CORS allows only the Vite origin on port 5173. The API jar needs `worker/lib/` beside it (both are built into `backend/api/target/` by `./mvnw package` or `verify`).

## Trust boundaries

![Trust boundaries](diagrams/trust-boundaries.svg)

| Boundary | Enforced there |
|---|---|
| Browser | Client checks mirror `RequestValidator` (only for feedback; the API re-checks); results are dropped when the file name or source changes; exports escape all text |
| API process | Loopback only; raw body over 6 × 128 KiB + 4 KiB → 413 before parsing; strict JSON, unknown fields → 400; `.java` basename, 128 KiB UTF-8, 5,000 lines; one analysis (429 otherwise); no source, stderr or exception text in responses or logs |
| Worker process | Request only on stdin, never in arguments; environment cleared (Windows keeps only `SystemRoot`); re-validation; javac with `--release 21 -proc:none -implicit:none`, never `generate()`; JDK-only resolution; 10 s kill, `-Xmx256m`, 4 MiB stdout and 64 KiB stderr caps |

The worker boundary limits resources; it is **not a security sandbox** (same OS user, same file and network rights). Safety rests on never compiling to bytecode, loading or running submitted code. See [SECURITY.md](../../SECURITY.md).

## Request flow

![Analysis request flow](diagrams/request-flow.svg)

1. The editor sends a frozen `{fileName, sourceCode}` snapshot to `POST /api/v1/analyses`.
2. `AnalysisController` caps and parses the body and runs `RequestValidator` (400/413 on failure).
3. `WorkerManager` takes the single permit (429 if busy or a previous worker is not confirmed dead) and calls `WorkerLauncher.run`.
4. The launcher starts `java -cp worker/lib/* com.codeguard.worker.WorkerMain` with fixed flags and writes the request to stdin.
5. The worker re-validates, then `AnalysisEngine` runs javac once and the AST parse once (each may fail on its own), runs the 21 rules, records each rule's status, deduplicates and summarizes.
6. The response comes back on stdout. `OK` → 200 with `COMPLETE`, `PARTIAL` or `FAILED`; timeout → 504; any other failure → 500. The permit is released only when the worker process is dead.
7. The UI shows the result only if the source and file name still match the request.

`GET /api/v1/rules` does not start a worker: it returns `RuleRegistry.catalog()` from the API process.

## Constraints

| Constraint | Value | Where |
|---|---|---|
| Input | one `.java` file name, 128 KiB UTF-8, 5,000 lines | `RequestValidator` (API and worker), `src/lib/source-input.ts` |
| Concurrency | one analysis, no queue | `WorkerManager` |
| Deadline | worker killed at 10 s from launch | `WorkerLauncher.DEADLINE` |
| Worker memory | 256 MiB Java heap (`-Xmx256m`), `-Xss2m` | `WorkerLauncher` |
| Rule thresholds | duplicate code 30 tokens, nesting 3, method length 50, parameters 5 (D-047) | [RULE_CATALOG.md](RULE_CATALOG.md) |
| Storage | none: no database, no files; source in memory only | — |

## Known limitations

- Process separation is not a sandbox; the heap cap is not a total memory cap, and CPU is bounded only by the 10 s deadline.
- If the API process itself dies mid-analysis, the worker is no longer supervised; a normal analysis ends on its own, but a pathological one runs until its `java` process is ended by hand. A restarted API does not know about it.
- Symbols are resolved against the submitted file and the JDK only; code that uses other libraries gets limitations or skipped checks, not guesses.
- The supported way to serve the UI is `npm run dev` on port 5173. `vite preview` (port 4173) or other hosts are blocked by CORS; there is no production web deployment.
- The API listens on IPv4 `127.0.0.1` only. Graceful shutdown is configured but not tested.
- Performance with all 21 rules has not been measured here; the worker README benchmark predates CG-19 and is not evidence for the current engine. The 1,000-line / 5 s target (NFR-001) is a test-plan item and is not verified in this document.

## Editing the diagrams

Edit the `.mmd` file (Mermaid; GitHub, VS Code and <https://mermaid.live> preview it), then regenerate its SVG with [mermaid-cli](https://github.com/mermaid-js/mermaid-cli) 12.x (12.2.0 made the current exports), which is not a project dependency:

```bash
npx -p @mermaid-js/mermaid-cli@12 mmdc -i docs/architecture/diagrams/system.mmd -o docs/architecture/diagrams/system.svg -b white -c docs/architecture/diagrams/mermaid-config.json
```

`mermaid-config.json` turns off HTML labels so the SVG also opens outside browsers (Office, Inkscape). Commit the `.mmd` and `.svg` together.
