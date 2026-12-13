# CodeGuard — mandatory instructions for contributors and AI agents

## Mission and source of truth

This is CodeGuard, a local, single-Java-file automated quality checker, not ClearQuery or any other project. Read README, PROJECT_STATUS, docs/decisions/DECISIONS.md and docs/SPECIFICATION.md first. The university brief summary governs deliverables; the approved decision register (including amendments) governs scope and engineering; the frozen API/rule contract after CG-14 governs interfaces; live Jira CG governs status, ownership and task acceptance. The local backlog is a public-safe planning snapshot. If sources conflict, state the conflict, stop the affected change and ask M1 to resolve it. Do not silently choose or invent requirements. Do not modify CQP/ClearQuery or unrelated projects/accounts.

## Before making any change

1. Identify the exact Jira key, owner, reviewer, requirements, blockers, due date and acceptance criteria. Verify current status with the human/live Jira where accessible; offline, label status unverified. Do not assume the issue is ready merely because a plan exists.
2. Read relevant files and git status, branch, current commit, and remote. Preserve existing uncommitted work; never overwrite/reinitialize an existing repository. Work on one authorized task only. A prerequisite is a completion gate; mocks/drafts may be used only where allowed and clearly labeled.
3. Present a concise plan, files likely changed, constraints, tests and risks. Implement only the authorized issue; no broad refactors, framework upgrades, dependencies or scope expansion without approval. If the requested task would change an approved decision, report the change proposal to M1 before doing it.
4. Fetch latest main; branch from verified current main (or designated agreed prerequisite branch, documented; do not merge unrelated branches). Name `feature/cg-<number>-short-name`, `fix/cg-<number>-short-name`, `docs/cg-<number>-short-name` or `chore/cg-<number>-short-name`. No direct push to main after repository initialization. Use least privilege and do not expose credentials. No force push, history rewrite, reset --hard, clean -fd, branch deletion with unmerged work, destructive actions or CI/branch-protection bypass. Never self-approve a PR or impersonate a reviewer.

## Engineering invariants

- Java 21, Spring Boot 3.5.x, Maven multi-module (api/core/worker), React TypeScript Vite, Tailwind + shadcn/ui, Monaco, two REST endpoints, local-only. No DB/login/AI/other source languages. Build dependencies pinned and installed only for the app; no dependency downloads for user input.
- No submitted Java code execution, no `generate()` or annotation processing, no user-controlled command line/shell, no arbitrary class loading or unrestricted application classpath. No network or raw source persistence/logging. Controlled local JVM worker; enforce 128 KiB / 5,000 lines / 10 seconds / one concurrent analysis. Process separation is not a full security sandbox. See SECURITY and architecture.
- Share one AST per request; compiler and parser independent where possible; rule classes independent with stable IDs; explicit skipped/failed statuses and limitations; deterministic aggregation; no unsupported guesses about correctness. Severity is not confidence. No fabricated source position; use nullable location when unavailable.
- UI: four routes; hooks/context, immutable result snapshot, invalidate stale results when code/name changes, no stale export as current. Client-side exports escape untrusted text. Keep frontend/backend types in sync.
- Respect D-047 thresholds and document D-059 boundary definitions. No AI in runtime detection or suggestions. If library/tool behavior is uncertain, verify actual docs/versions and test; never claim results without evidence.

## Test, review, handoff

Run task-specific unit tests, positive/negative cases, relevant boundaries, integration where appropriate, and existing checks. Record commands, exit codes, environment, actual results, skipped tests and reasons. Do not create fake test reports, screenshots, CI status, passing claims or completed Jira records. Update requirement traces and docs. If a failure is due to environment, report exact blocker instead of removing tests. Do not alter other members' work or disable quality checks to pass CI.

Commit focused changes with Jira key; push only the task branch; open PR to main with description, actual test evidence, acceptance criteria and risks. A different human reviewer approves and checks pass before merge (sole exception: the owner, M1, may merge own PRs without approval under A-055a; checks still apply; agents never use it). Only an authorized human or explicitly authorized agent may merge after verifying those gates; report if protections unavailable. Update Jira only when authorized and with evidence. A task is Done only after accepted/reviewed/merged where applicable, not just code written.

## Public repository hygiene

No tokens, PATs, passwords, access codes, session cookies, keys, university brief/book PDFs, private course files, instructor data, private Jira exports/account IDs, email addresses, private screenshots, real submitted source, or personal information. Use synthetic examples; public visibility is not consent to publish personal data. No private links/receipts in git history. Do not add a license without the owner's explicit approval. If sensitive material is encountered, do not print or upload it; notify M1 privately and stop affected work. See SECURITY.md.

## Agent output at each task checkpoint

State issue and branch/commit; work completed; files changed; commands and test results; acceptance checklist; unresolved blockers/limitations; PR URL and review status; next recommended action. Distinguish proposed, implemented, verified, approved and merged. Never imply you executed a step you did not execute.
