# Decision register — approved baseline

D-001–D-060 were approved in the project planning conversation. Preserve the original wording for traceability. The operational amendments below take precedence where the older wording differs; they are not retroactive changes to unrelated decisions.

| ID | Topic | Original approved decision |
| --- | --- | --- |
| D-001 | Backend Language | Java 21 LTS |
| D-002 | Backend Framework | Spring Boot 3.5.x |
| D-003 | Frontend Framework | React + TypeScript |
| D-004 | Frontend Build Tool | Vite |
| D-005 | UI Styling | Tailwind CSS + shadcn/ui |
| D-006 | Code Editor | Monaco Editor |
| D-007 | Architecture | Layered Modular Monolith |
| D-008 | Compilation Analysis | Java Compiler API |
| D-009 | Static Analysis | JavaParser + Symbol Solver |
| D-010 | Detection Approach | Custom Rule-based Analysis |
| D-011 | Communication | REST API + JSON |
| D-012 | Database | No Database in MVP |
| D-013 | Backend Testing | JUnit + Mockito + MockMvc |
| D-014 | Frontend Testing | Vitest + React Testing Library |
| D-015 | Version Control | GitHub Monorepo |
| D-016 | Report Format | HTML + JSON |
| D-017 | Deployment | Local Web Application |
| D-018 | Security | Static Analysis Only — No User Code Execution |
| D-019 | Project Name | CodeGuard |
| D-020 | Book Chapter | Chapter 12 — System Test Planning and Automation |
| D-021 | Methodology | Agile — Lightweight Scrum |
| D-022 | Input Scope | Single Java file per analysis |
| D-023 | Input Methods | Upload + Paste + Edit + Sample Code |
| D-024 | Severity Levels | Critical / High / Medium / Low |
| D-025 | Functional Scope | 45 Functional Requirements |
| D-026 | Quality Requirements | 12 Non-Functional Requirements |
| D-027 | Suggested Solutions | Rule-based suggestions — No AI |
| D-028 | Analysis Behavior | Partial results with explicit limitations |
| D-029 | Dependency Scope | Standard JDK — No external dependency downloads |
| D-030 | Testing Strategy | Positive, Negative, Edge Case & Integration Testing |
| D-031 | Project Scope | Approve In Scope & Out of Scope |
| D-032 | Project Management | Jira for tasks + GitHub for source code |
| D-033 | Backend Structure | Maven Multi-module: API + Core + Worker |
| D-034 | Analysis Pipeline | Compiler Analysis + AST + Custom Rules |
| D-035 | Rule Design | Independent Rule Classes + Shared Interface |
| D-036 | Parsing Strategy | Shared AST per Analysis Request |
| D-037 | API Design | Two REST Endpoints — Analysis & Rules |
| D-038 | Analysis Execution | Synchronous REST Request |
| D-039 | Resource Isolation | Separate Local JVM Worker |
| D-040 | Analysis Status | COMPLETE / PARTIAL / FAILED |
| D-041 | Defect Confidence | DEFINITE / POTENTIAL |
| D-042 | Data Models | Java Records / DTOs / Enums — No JPA |
| D-043 | Frontend Navigation | React Router — Four Pages |
| D-044 | State Management | React Hooks + Context as Needed |
| D-045 | Report Generation | Client-side HTML & JSON Export |
| D-046 | Resource Limits | 128 KiB / 5,000 Lines / 10s Timeout / 1 Concurrent Analysis |
| D-047 | Rule Thresholds | 50 Method Lines / 5 Parameters / 3 Nesting Levels / 30 Duplicate Tokens |
| D-048 | Documentation | UML Diagrams + RTM + Test Documentation |
| D-049 | Security | Restricted JDK Resolution + No Annotation Processing + Localhost Only |
| D-050 | Result Consistency | Invalidate Stale Results After Source Code Changes |
| D-051 | Project Management | Scrum — Three Short Sprints |
| D-052 | Jira Configuration | CodeGuard / CG / 12 Epics |
| D-053 | Project Backlog | 40 Tasks — 138 Estimated Story Points |
| D-054 | Team Distribution | Four Active Members — Proposed M1–M4 Allocation |
| D-055 | Git Workflow | Protected Main + Feature Branches + Pull Requests |
| D-056 | Quality Control | Mandatory Code Review + CI + Definition of Done |
| D-057 | Testing Targets | 50–70 Tests + Full Requirements Traceability |
| D-058 | Delivery Milestones | Feature Freeze 17 Dec / Release Candidate 19 Dec / Submit 20 Dec |
| D-059 | Rule Measurement | Deterministic Threshold Counting & Documented Boundary Cases |
| D-060 | Chapter Preparation | Four Contributions — Consolidated by Team Leader |

## Operational amendments and clarifications (user-directed)

- **A-052 (D-052):** Jira CG is a Team-managed Business / Project Management project. It now has three Sprint Workstreams (CG-1, CG-2, CG-3) rather than twelve category Workstreams. All 40 task keys and 70 dependency links were preserved, and the nine superseded Workstreams were removed by the project owner. The `e01`–`e12` labels remain historical topic classifications. This is a change in organization, not a new feature scope. Sprints are planning groups, not native Scrum-board sprints.
- **A-054 (D-054):** Four active members assigned as M1–M4. Fifth registered member has no implementation task; university attendance/participation rule still applies. Real identities and GitHub handles are coordinated privately.
- **A-PUB (D-015/D-055):** Owner explicitly requests PUBLIC GitHub repository (supersedes earlier private recommendation and any private-repo wording in CG-13). Public source code is not permission to publish private records or third-party course materials. No license has been approved; do not select one automatically.
- **A-055 (D-055/D-056):** Every change after initial repository initialization is delivered via a short-lived task branch and PR to `main`. Merge only after a different human reviewer approves and required checks pass. Do not rewrite main history; revert via a new PR. A branch is not a backup after deletion. Use commits/tags and GitHub revert for recovery.
- **A-055a (A-055/D-056, owner-directed 13 Dec 2026):** Human PR approval is no longer mandatory; this supersedes A-055's "merge only after a different human reviewer approves". Any authorized contributor may merge their own PR once required checks pass. `main` is protected by one active ruleset, `main-ci-and-integrity`, with zero bypass actors (applies to everyone, including the owner): PR required (0 approvals), review threads resolved, `validate-baseline`, `backend` and `frontend` checks required on an up-to-date branch, no direct push, no force push, no deletion. Peer review stays recommended, and the planned reviewer pairs remain the default people to ask. AI agents still do not approve or merge PRs unless explicitly authorized.
- **A-051 (D-051/D-058):** Sprint 0 spans 13–14 Dec (contract gate 13 Dec), Sprint 1 14–17 Dec, Sprint 2 18–20 Dec. Early draft/start dates on individual tasks remain valid. All dates are 2026, Africa/Cairo.

## Change control

An AI agent may propose a change, not approve it. Record the issue, current decision, alternative, impact on FR/NFR, tests, security and schedule; ask M1 for explicit approval. Update this register via a reviewed PR and synchronize Jira only when authorized. Exact dependency patch versions, final DTO schemas, stable rule identifiers and measurement edge semantics are to be pinned/frozen in CG-13/CG-14, not presumed implemented by this package.
