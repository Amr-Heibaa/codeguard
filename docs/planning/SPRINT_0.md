# Sprint 0 — Foundation & Contracts (CG-1)

Contract gate 13 Dec; parser/UI scaffold handoff 14 Dec. Do not block early chapter reading and mock drafting.

4 tasks / 13 SP. Ordered by audited Jira rank; completion dependencies are listed below.

## CG-13 (T01) — Initialize Monorepo & CI

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 2 SP | **Window:** 2026-12-13 to 2026-12-13

**Blocked by:** None  
**Blocks:** CG-14

### Execution steps
1. Initialize public monorepo per A-PUB.
2. Maven parent and api/core/worker.
3. Java 21, Spring Boot 3.5.x.
4. React/Vite/TS lockfile.
5. wrapper, ignore files, README, CI.
6. verify clean clone and protected main settings.

### Deliverables
Buildable scaffold, locks, CI workflow and real run URL.

### Acceptance and test evidence
Both builds and baseline tests pass; PR and green required CI checks required; human review optional (A-055a); no secrets. Demonstrate failed test blocks CI and clean test passes.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-14 (T02) — Define Shared Models & API Contracts

**Owner:** M1 | **Reviewer:** M3 | **Estimate:** 3 SP | **Window:** 2026-12-13 to 2026-12-13

**Blocked by:** CG-13  
**Blocks:** CG-15, CG-16, CG-23, CG-27, CG-39

### Execution steps
1. Freeze shared Java records, enums, Rule interface/context, TS types, all 21 stable rule IDs, diagnostics ownership, REST and worker IPC contract. Specify nullable locations, UTF-16 coordinates, statuses and fixtures.

### Deliverables
API_CONTRACT, RULE_CATALOG, DTOs, schemas and JSON fixtures.

### Acceptance and test evidence
Four owners acknowledge v1; serialization round-trip, valid/invalid and partial/failed fixtures; exact schema parity.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-23 (T11) — Shared AST Parser & Symbol Resolver

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 5 SP | **Window:** 2026-12-13 to 2026-12-14

**Blocked by:** CG-14  
**Blocks:** CG-18, CG-24, CG-26, CG-33, CG-34, CG-35, CG-36, CG-43, CG-44, CG-45

### Execution steps
1. JavaParser Java 21, one shared parse, tokens and positions.
2. restrict to file+JDK, never application classpath/external download.
3. record parse and resolution limitations.

### Deliverables
AstParser, resolver, fixtures, tests.

### Acceptance and test evidence
Valid/malformed, nested scope and shadowing, JDK type and missing external class; no network.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.

## CG-27 (T15) — Initialize React UI & Routing

**Owner:** M2 | **Reviewer:** M4 | **Estimate:** 3 SP | **Window:** 2026-12-13 to 2026-12-14

**Blocked by:** CG-14  
**Blocks:** CG-28, CG-37, CG-46, CG-47

### Execution steps
1. Shared Tailwind/shadcn layout.
2. React Router four pages, hooks/context and mock fixtures.
3. local bundled assets.

### Deliverables
UI shell, routes, typed fixtures and component tests.

### Acceptance and test evidence
All four routes render, TS builds, navigation works and no runtime remote service.

### Handoff
Post PR/artifact links, actual test evidence, limitations and review result in the live issue; honor completion gates. Do not mark Done before accepted and merged where applicable.
