# Claude Code project entrypoint

## Skills Mapping

Invoke only when the trigger applies; keep context small.

| Trigger | Skill / reference |
|---|---|
| Any coding task (default) | `ponytail`: smallest complete change |
| Starting a Jira CG task | Read the issue in live Jira (browser), then AGENTS.md + docs/planning/SPRINT_*.md for that key |
| New feature or behavior | `superpowers:brainstorming` → `superpowers:writing-plans` |
| Implementing logic or a bug fix | `superpowers:test-driven-development`; bugs: `superpowers:systematic-debugging` |
| Before claiming done, commit or PR | `superpowers:verification-before-completion` (run `backend/./mvnw -B verify` and `frontend/npm run lint && npm test && npm run build`) |
| Reviewing a change or PR | `ponytail-review` or `code-review`; security-sensitive (worker, input limits): `security-review` |
| Branch ready for PR | `superpowers:finishing-a-development-branch` + CONTRIBUTING.md (never merge or self-approve) |
| Codebase/architecture questions | `graphify` if `graphify-out/` exists, else docs/architecture/ |

Build facts: JDK 21 must be `JAVA_HOME` (enforcer rejects others); Maven via wrapper only; Node ≥22.12; CI = `.github/workflows/ci.yml` (jobs `backend`, `frontend`) + `baseline-validation.yml`.

Read and follow [AGENTS.md](AGENTS.md) in full before edits. It is the canonical shared AI policy. Read README.md and PROJECT_STATUS.md, then the decision register, specification, architecture, relevant sprint/task and test plan. Use the exact Jira issue assigned by the human. Ask only for genuinely missing permissions/identity/approval or material conflicts; do not ask the user to repeat documented decisions.

**Initial bootstrap:** CG-13 is the first authorized implementation issue, but only when the user requests it. A package upload/initial PR does not by itself complete CG-13. Do not create app code, make network/browser changes, push, merge or update Jira beyond the authorized task. If you are asked to bootstrap GitHub, follow docs/delivery/BOOTSTRAP_GUIDE.md and the separate operator prompt. Do not touch ClearQuery.

Use actual tooling and tests, not speculative success. Never self-approve or bypass required human review. Follow CONTRIBUTING.md for branch names and PR workflow.
