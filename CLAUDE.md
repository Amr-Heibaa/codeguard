# Claude Code project entrypoint

Read and follow [AGENTS.md](AGENTS.md) in full before edits. It is the canonical shared AI policy. Read README.md and PROJECT_STATUS.md, then the decision register, specification, architecture, relevant sprint/task and test plan. Use the exact Jira issue assigned by the human. Ask only for genuinely missing permissions/identity/approval or material conflicts; do not ask the user to repeat documented decisions.

**Initial bootstrap:** CG-13 is the first authorized implementation issue, but only when the user requests it. A package upload/initial PR does not by itself complete CG-13. Do not create app code, make network/browser changes, push, merge or update Jira beyond the authorized task. If you are asked to bootstrap GitHub, follow docs/delivery/BOOTSTRAP_GUIDE.md and the separate operator prompt. Do not touch ClearQuery.

Use actual tooling and tests, not speculative success. Never self-approve or bypass required human review. Follow CONTRIBUTING.md for branch names and PR workflow.
