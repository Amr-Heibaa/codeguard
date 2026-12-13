# System architecture — approved design baseline, implementation pending

D-007, D-033–D-050 govern. Layered modular monolith: local React SPA communicates JSON REST with one Spring Boot backend. A separate local JVM worker runs the analyzer-core library under supervision. This is not microservices, no network API between worker and backend, no database. The backend API process and worker are separate for resource control, not a complete sandbox.

```mermaid
flowchart TD
  U[User: local browser] --> F[React / TypeScript / Monaco]
  F <-->|REST JSON / localhost| A[Spring Boot API: controller, validation, service]
  A <-->|Bounded local IPC| W[Isolated JVM worker]
  W --> C[Compiler parse + analyze]
  W --> P[Shared JavaParser AST + restricted symbol resolver]
  C --> R[Rule registry and diagnostics mapping]
  P --> R
  R --> D[Dedup, summary, status and limitations]
  D --> W
  F --> E[Client-side HTML and JSON export]
```

## Component responsibilities

| Component | Module | Responsibility |
|---|---|---|
| AnalysisController | api | POST analysis, GET rules, input validation and error translation |
| AnalysisService / WorkerManager | api | One request at a time, process lifecycle, deadline, cleanup and IPC |
| AnalysisEngine | analyzer-core | Orchestrate compiler and parser independently, shared context, rule execution |
| CompilerAnalyzer | analyzer-core | In-memory javac diagnostics, never generate or execute user code |
| AstParser / SymbolResolver | analyzer-core | One Java 21 AST, tokens/ranges, restricted JDK and same source |
| AnalysisRule / RuleRegistry | analyzer-core | Independent rules with prerequisites and metadata |
| DefectAggregator / SummaryGenerator | analyzer-core | Stable dedup, sort, totals, statuses/limitations |
| WorkerMain | analyzer-worker | Local process entry point, parse bounded request, invoke engine, serialize result |
| Editor / Dashboard / Rules / Reports | frontend | Typed API, state, source highlight, filters, catalog, local export |

Dependency direction: api consumes core contracts; worker depends on core; core must not depend on Spring API or frontend; frontend consumes frozen DTO schema, not Java classes. CG-13 pins packages/build plugins and establishes Maven modules; CG-14 freezes DTOs, ownership and worker protocol. Final package names proposed as `com.codeguard` (not frozen before CG-13). Do not introduce JPA, Redux, microservices, database, external AI or runtime execution.

## Analysis lifecycle

1. Validate single `.java` filename and source size/lines, reject unsafe inputs. One concurrent analysis; busy response rather than unbounded queue. Capture client snapshot.
2. Launch isolated worker via fixed arguments and bounded JSON protocol. No shell, no user-code execution. Enforce hard 10s deadline and bounded resources. Compiler and AST stages run independently where possible.
3. `JavacTask.parse()` and `.analyze()` with JDK-only configuration, `-proc:none`, no `.generate()`. AST parse once with JavaParser. Symbol resolution constrained to input file and standard JDK. Capture diagnostics; absence of external context is an explicit limitation.
4. Execute eligible independent rules; record statuses, partial limitations; dedup overlaps by frozen ownership/source identity. Return deterministic findings, summary, confidence and actual locations where known.
5. Map worker outcome to HTTP vs analysis status. UI presents results only for exact current input snapshot; source/name edit invalidates markers/export. Reports generated locally, escape text.

## Frontend routes

`/` Analyzer Workspace (M2); `/dashboard` (M3); `/rules` (M4); `/reports` (M4). Shared shell/hooks/context, no Redux. Use mock fixtures only during development; do not represent mock results as actual integration evidence. UI is English (working convention). Desktop-friendly and accessible controls, status/label not color alone.

## Security and limits

Localhost only. No arbitrary class loading/dependency downloads, no user source logging or storage, no annotation processors; 128 KiB UTF-8 and 5,000 lines (line-count edge cases frozen in CG-14), 10-second worker timeout, one concurrent analysis. 1,000-line / 5-second performance target is not proven. Worker process separation alone is not full sandboxing. See SECURITY.md.

## Required diagrams and final documentation

CG-20: architecture/component/deployment and reproducible README. CG-32: use case/user flow. CG-49: class/sequence/activity and guide. Editable diagram source + export, consistent terminology, mark proposed until verified against actual code. No ERD because no database. This Mermaid diagram is a design sketch, not evidence of a built system.
