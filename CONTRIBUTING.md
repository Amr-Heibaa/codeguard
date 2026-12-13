# Contribution workflow

## Ownership and assignment

M1 (Amr) = Team Leader & Core Backend Developer (backend integration; keeps all ten M1 tasks); M2 = AST, variables and frontend workspace; M3 = logic and QA/dashboard; M4 = maintainability and reporting. Each has ten implementation/planning/delivery tasks (35/34/35/34 SP); verify live Jira assignees. M1↔M3 and M2↔M4 are primary reviewer pairs. Real names and GitHub usernames are kept in the team's private coordination channels; do not guess usernames or publish account details.

## Git and PR workflow

1. Confirm Jira task is assigned to you, understand predecessors and acceptance. Record status only when work actually starts.
2. Clone the public repository, inspect `git status`, fetch main. Preserve local modifications. `git switch main` and `git pull --ff-only origin main` only on a clean working tree; use task branch `git switch -c feature/cg-14-shared-contracts` (example), or docs/fix/chore prefix. If branch exists, inspect it instead of resetting/replacing. If dependent PR not merged, request agreed integration plan; never silently base on unrelated work.
3. Implement one task and tests. Review diff, run test commands and scan for secrets before staging. Stage specific intended files; use `git commit -m "CG-14: define shared contracts"` (example). Push `git push -u origin feature/cg-14-shared-contracts`. No direct push to main after initial GitHub README seed.
4. Open PR against `main`. Include Jira key, summary, why, FR/NFR/decisions, tests with actual logs or safe links, limitations and reviewer. CI must pass and review threads must be resolved; approval from another member is recommended but not required (A-055a). Request changes where needed, push follow-ups to same branch. Do not auto-approve or bypass checks. M1 approves merge policy/exception explicitly if a platform limitation occurs; otherwise leave PR open.
5. Merge (the author may merge their own PR) after required checks pass (squash merge recommended if team agrees; not an approved mandate). Verify merged commit and CI, then update Jira with evidence. Delete merged branch only if team agrees and no unmerged work; do not rely on branch deletion for rollback.

## Commit authorship and AI-use disclosure

- Commit as yourself: `git config user.name` and `user.email` must be the identity linked to your own GitHub account (check that your commits show your username on GitHub). Never commit under another member's identity.
- When Claude Code helped with a change, the commit message and PR description end with the plain-text line from `.claude/settings.json` (`AI assistance: Claude Code was used ...`). Do not add a `Co-Authored-By` trailer for an AI tool; the human author owns and has reviewed the change. Other AI tools: add an equivalent plain-text line by hand. Do not remove or hide this disclosure.
- Keep `Co-Authored-By: Name <email>` trailers for real team members who co-wrote a commit (GitHub noreply address if they prefer).
- University AI-use rules take priority. If the course requires a different disclosure format, follow it and update `.claude/settings.json` through a PR.
- Do not rewrite published history to change authorship or trailers; old commits stay as they are.

## Main protection / repository settings (owner only)

Enable branch protection or ruleset for `main` when supported: require PR before merging (0 required approvals, A-055a), required status checks after real CI check names exist, branches up to date, require conversation resolution, prevent force pushes and deletion, zero bypass actors (current ruleset: `main-ci-and-integrity`). Do not require a not-yet-existing CI check that deadlocks setup. For initial bootstrap, owner creates `main` with GitHub's README seed, creates bootstrap branch with package, opens a PR, and merges once required checks pass (human approval optional, A-055a). If a setting is unavailable, report exact limitation; manual policy remains required, no direct pushes. Public repository visibility does not permit arbitrary users to push; only verified collaborators receive write access.

## Rollback

Use GitHub Revert or `git revert` of the problematic commit/merge on a new `fix/cg-<id>-revert-...` branch, open PR and test/review it. Prefer a known release tag/commit for reproducibility. Never force-push or erase shared history; do not assume simply switching branches rolls back main. For merge commits, determine correct parent with human review; prefer GitHub's revert PR when offered.

## Definition of Done

Implementation complete; acceptance criteria met; positive, negative and relevant boundary tests; no new failing tests; CI passes; peer review recommended; documentation/trace updated; PR merged where applicable; Jira status/evidence updated. Non-code deliverables need human verification and real artifact evidence. See AGENTS.md and SECURITY.md.
