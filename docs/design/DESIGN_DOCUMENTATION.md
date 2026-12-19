# CodeGuard detailed design documentation

This document is the design index for the integrated CodeGuard candidate. It connects the implemented types and request lifecycle to the approved requirements and actual evidence without repeating the detailed component documents created by CG-20, CG-32 and CG-52.

## Scope and governing sources

CodeGuard is a local layered modular monolith for static analysis of one Java 21 source file. The approved [specification](../SPECIFICATION.md), [decision register](../decisions/DECISIONS.md), frozen [API contract v1](../architecture/API_CONTRACT.md) and canonical [rule catalog](../architecture/RULE_CATALOG.md) govern this design. D-048 requires UML, requirements traceability and test documentation; this package adds the class, analysis sequence and user activity views.

The application has no database, login, runtime AI, cloud service or submitted-code execution. The React SPA calls a loopback Spring Boot API, which supervises one short-lived worker JVM per analysis. The worker uses javac analysis plus one shared JavaParser AST and 21 independent rule implementations.

## Design views

Every diagram has an editable Mermaid `.mmd` source and the committed SVG export next to it.

### Class view

![Implemented analysis classes and dependencies](diagrams/class.svg)

[Editable Mermaid source](diagrams/class.mmd)

The diagram intentionally shows collaboration boundaries rather than every DTO field or all 21 concrete rule classes. Names and operations were cross-checked against:

- `frontend/src/hooks/AnalysisProvider.tsx` and `frontend/src/services/api.ts`;
- `AnalysisController`, `WorkerManager` and `ApiConfig` in `backend/api`;
- `WorkerLauncher` and `WorkerMain` in `backend/analyzer-worker`;
- `AnalysisEngine`, `RuleRegistry`, `CompilerAnalyzer`, `AstParser`, `DefectAggregator` and `SummaryGenerator` in `backend/analyzer-core`;
- the contract records under `com.codeguard.core.contract`.

`ApiClient` is the diagram label for the exported TypeScript functions in `services/api.ts`, not a Java class. Package-private Java types are shown because they are real runtime collaborators.

### Analysis sequence

![End-to-end analysis sequence](diagrams/analysis-sequence.svg)

[Editable Mermaid source](diagrams/analysis-sequence.mmd)

The sequence distinguishes HTTP transport status from `AnalysisResult.status`. A valid worker response is HTTP 200 even when the analysis is `PARTIAL` or `FAILED`; timeout and worker transport failures have no partial result. Compiler and AST stages are independent where possible, and every catalog rule receives the same read-only `SharedAnalysisContext`.

### User activity

![User analysis, recovery and export activity](diagrams/analysis-activity.svg)

[Editable Mermaid source](diagrams/analysis-activity.mmd)

The activity view includes client validation, retryable transport errors, stale-result invalidation, partial/failed disclosure and both client-side export choices.

The broader system context, module component, deployment and trust-boundary views remain canonical in [CG-20 architecture](../architecture/ARCHITECTURE.md#system); they are linked rather than duplicated here.

## Runtime responsibilities

| Layer | Implemented responsibility | Primary source |
|---|---|---|
| React UI | Four routes; source input; immutable result snapshot; stale-result invalidation; markers, filtering, details, preview and safe downloads | [frontend guide](../../frontend/README.md), [editor guide](../guides/VARIABLE_ANALYSIS_AND_EDITOR.md) |
| REST API | Strict body cap and JSON; v1 validation; two endpoints; HTTP mapping; loopback/CORS policy | [API README](../../backend/api/README.md), [API contract](../architecture/API_CONTRACT.md) |
| Supervisor | One permit; fixed child command; capped IPC; 10-second deadline; fail-closed worker termination | [worker README](../../backend/analyzer-worker/README.md) |
| Worker | Revalidates one request, invokes the engine, writes one v1 response; never writes source to disk | `WorkerMain` and [worker IPC](../architecture/API_CONTRACT.md#worker-ipc-api--analyzer-worker) |
| Compiler stage | In-memory javac parse/analyze with `--release 21 -proc:none -implicit:none`; owned diagnostic mapping | [compiler analyzer](../architecture/COMPILER_ANALYZER.md) |
| AST stage | One JavaParser AST and JDK-only symbol resolution; unavailable state carries limitations | [AST interface](../architecture/AST_INTERFACE.md) |
| Rule engine | Frozen catalog order; independent rules; explicit `EXECUTED`, `SKIPPED` or `FAILED`; deterministic dedup/sort/summary | [analysis engine](../architecture/ANALYSIS_ENGINE.md), [rule catalog](../architecture/RULE_CATALOG.md) |
| Reporting | Contract-v1 preview; escaped standalone HTML and formatted JSON generated from the current browser snapshot | [CG-52 evidence](../testing/CG-52_EVIDENCE.md) |

## Data and state design

The request boundary accepts exactly `AnalysisRequest { fileName, sourceCode }`. The API assigns a UUID and wraps the validated values in a `WorkerRequest` with protocol version 1. The worker returns `WorkerResponse { protocolVersion, result }`.

`AnalysisResult` contains identity/metadata, derived status, summary, deterministically ordered defects, limitations and exactly one execution status for each catalog rule. DTO shapes and enums are duplicated in Java and TypeScript but kept equal through shared-fixture parity tests.

The frontend owns only transient in-memory state. `AnalysisProvider` freezes the submitted snapshot and the accepted result. File-name or source edits immediately clear the result and abort the client request; the backend worker may continue, but its response is ignored. No stale result can be exported as current.

## Analysis invariants

1. `RequestValidator` enforces one `.java` basename, nonblank text, 128 KiB UTF-8 and 5,000 lines at API and worker boundaries.
2. `WorkerManager` permits one analysis and releases only after the worker is confirmed dead.
3. `WorkerLauncher` uses a fixed executable, flags, class path and main class; request data is stdin JSON, never a command argument.
4. `WorkerMain` revalidates and invokes `AnalysisEngine`; it does not call a shell, generate bytecode, load submitted classes or execute submitted code.
5. `AnalysisEngine` calls the compiler once and parser once, builds one shared context, and visits catalog rules in order.
6. One stage/rule failure does not erase independent findings. Unknown facts become limitations or skipped/failed statuses rather than guessed findings.
7. `DefectAggregator` deduplicates by rule and location, sorts deterministically and assigns stable per-result `defect-N` IDs; `SummaryGenerator` derives totals and status.
8. Nullable locations are preserved. Lines/columns are 1-based UTF-16 coordinates with an exclusive end so the UI can map directly to Monaco.

## Security, privacy and failure design

The trust boundaries and controls are specified in [SECURITY.md](../../SECURITY.md) and visualized in the [CG-20 trust-boundary diagram](../architecture/ARCHITECTURE.md#trust-boundaries). Key design consequences are:

- all services bind to the local development origins; source is not sent to an external runtime service;
- annotation processing and implicit compilation are disabled and `generate()` is never called;
- source, worker stderr and parser exception text are excluded from responses and logs;
- worker heap, pipes, input, deadline and concurrency are bounded, while documentation explicitly states that process separation is not an OS sandbox;
- HTML export escapes every untrusted field and includes no active script;
- partial analysis is a first-class successful response, while transport failures use the frozen error envelope.

The full HTTP/error matrix is in the [API contract](../architecture/API_CONTRACT.md#http-status-vs-analysis-status) and the user recovery actions are in the [user guide](../user-guide/USER_GUIDE.md#6-error-and-limitation-states).

## Requirements and verification links

The [RTM](../testing/RTM.csv) is the requirement-level source of truth for all 45 functional, 12 non-functional and 22 checklist rows. This design package does not duplicate pass/fail counts from evidence files.

| Concern | Trace/evidence |
|---|---|
| Input, Monaco, markers and stale-result behavior | [CG-32 editor guide](../guides/VARIABLE_ANALYSIS_AND_EDITOR.md), [CG-30 evidence](../testing/CG-30_EVIDENCE.md) |
| Engine, REST and packaged worker | [analysis engine](../architecture/ANALYSIS_ENGINE.md), backend unit/integration tests and RTM rows |
| Maintainability rules, preview and HTML/JSON export | [CG-52 evidence](../testing/CG-52_EVIDENCE.md) and `samples/reports/` |
| CG-49 clean-start and walkthrough | [CG-49 evidence](../testing/CG-49_EVIDENCE.md) and [real screenshots](../user-guide/USER_GUIDE.md#3-analyze-a-file) |
| Planned strategy and scenario identifiers | [test plan](../testing/TEST_PLAN.md), [test cases](../testing/TEST_CASES.csv) |

## Diagram maintenance

Edit the `.mmd` sources, then regenerate all three exports with Mermaid CLI 12.x and the existing CG-20 configuration:

```bash
npx -p @mermaid-js/mermaid-cli@12 mmdc -i docs/design/diagrams/class.mmd -o docs/design/diagrams/class.svg -b white -c docs/architecture/diagrams/mermaid-config.json
npx -p @mermaid-js/mermaid-cli@12 mmdc -i docs/design/diagrams/analysis-sequence.mmd -o docs/design/diagrams/analysis-sequence.svg -b white -c docs/architecture/diagrams/mermaid-config.json
npx -p @mermaid-js/mermaid-cli@12 mmdc -i docs/design/diagrams/analysis-activity.mmd -o docs/design/diagrams/analysis-activity.svg -b white -c docs/architecture/diagrams/mermaid-config.json
```

Commit each SVG with its source and rerun link validation after moving or renaming any documentation file.
