# Claude Code project entrypoint

## Skills Mapping

Invoke only when the trigger applies; read only the referenced files.

| Trigger | Skill / reference |
|---|---|
| Any coding task (default) | `ponytail` (smallest complete change) |
| Start a Jira CG task | Live Jira issue (user's Chrome, read-only) → AGENTS.md → `docs/planning/SPRINT_*.md` section for the key; verify blockers Done + merged |
| Sync repo with Jira (docs only) | Jira read-only → `docs/planning/{BACKLOG.md,backlog.json,SPRINT_*.md}`, `docs/delivery/CHAPTER_12_PLAN.md`, PROJECT_STATUS; `python scripts/validate_baseline.py`; `docs/cg-<n>-…` branch |
| Chapter 12 (CG-21/31/41/51) | `docs/delivery/CHAPTER_12_PLAN.md`; output `presentations/chapter-12/cg-<n>/` (one-page DOCX, 4–5 slide PPTX with notes, `HANDOFF.md`), match merged parts' style; never commit book PDFs, page images or copied text. Consolidation (done, CG-21): `cg-21/CG-21_Chapter12_Consolidated_*` (4-page DOCX+PDF, 19 slides); edit those files, don't rebuild from parts |
| Project deck / demo video (CG-50) | `presentations/project/` (`HANDOFF.md`, evidence ledger); re-record with `recording/` (Playwright `record.cjs` vs real API JAR + `npm run dev`, Windows System.Speech `tts.ps1`, `mux.py`); tools already local, no installs: FFmpeg under `%LOCALAPPDATA%\Microsoft\WinGet\Packages\Gyan.FFmpeg*`, Playwright in npm `_npx` cache with `CHROME_EXE`=`ms-playwright\chromium-1255`; record 1280×720 then upscale (Playwright never upscales); block Kaspersky injection; don't run Maven verify alongside other heavy work (worker 10 s timeout) |
| Office render/QA on this machine | No LibreOffice: PowerPoint/Word COM (`Presentations.Open` → `SaveAs` 32 / `Slide.Export`; Word `ExportAsFixedFormat` 17, `ComputeStatistics(2)` = pages), PyMuPDF for page images; `validate.py` misses doubled `<a:pPr>` and `adj` on diamonds, which PowerPoint refuses, so always test-open in PowerPoint |
| Read the private book PDF | `anthropic-skills:pdf`; text layer is only a watermark, so render assigned pages outside the repo and read them as images |
| Build or edit a DOCX / PPTX deliverable | `anthropic-skills:docx` / `anthropic-skills:pptx`; run its `validate.py`, render in Office, inspect every page |
| Polish report, slide or speaker-note prose | `humanizer` (embedded mode); then recheck facts, numbers and page citations against the source |
| New feature/behavior | `superpowers:brainstorming` → `superpowers:writing-plans` |
| Logic or bug fix | `superpowers:test-driven-development`; bugs `superpowers:systematic-debugging` |
| AST/symbol work or writing an AST rule | `docs/architecture/AST_INTERFACE.md`; `core.ast` (`AnalysisContext.ast()`, `SymbolResolver`, `SourceLocations`); JDK-only resolution, empty = skip, never re-parse |
| Frontend UI/page work (CG-28/37/46) | `frontend/README.md` (shell handoff); pages in `src/pages`, shared UI `src/components` (+`ui/` shadcn), state `useAnalysis()` (D-044, no store libs), mocks `src/services/mocks.ts`; no remote fonts/CDN/services |
| Report preview or HTML/JSON export (CG-47, CG-48) | `frontend/README.md` "Reports"; `src/lib/report.ts` `buildReport(result)` for all display text (plain text: exporters escape it), JSON from `result` itself; source is `useAnalysis().result` only (`null` = stale, no export); `superpowers:test-driven-development`, export also `security-review` |
| Duplicate code / token-stream rules (CG-43, QUAL-01) | `docs/architecture/RULE_CATALOG.md` "Duplicate code"; `core.rules.DuplicateCodeRule`; shared `cu.getTokenRange()`, skip `isWhitespaceOrComment()`, threshold 30 (D-047), keep work linear; `superpowers:test-driven-development` |
| Complexity / method metrics (CG-45, QUAL-04/05/06) | `docs/architecture/RULE_CATALOG.md` "Measurement conventions"; `core.rules.{NestingDepthRule,MethodLengthRule,ParameterCountRule}`; limits 3/50/5 (D-047), stop at `BodyDeclaration` so nested types count separately, walk iteratively; `superpowers:test-driven-development` |
| Compiler diagnostics / javac-owned rules (CG-16, CG-25/26/33/36) | `docs/architecture/COMPILER_ANALYZER.md`; `core.compiler` (`CompilerAnalyzer.analyze` once per request, `DiagnosticOwnership.TABLE` one owner per code, reuse `CompilerDiagnosticRule`); key on `code`, never `message`; no `generate()`, empty class path; update `compiler-diagnostics.example.json` with real output |
| Integration / all-rules checks (CG-19; CG-30/40/52 build on it) | `docs/architecture/ANALYSIS_ENGINE.md` "Coverage"; `RuleRegistryTest` (21 = catalog, javac owners registered), `SampleFixturesTest` (`samples/` → exact `RULE@line`), `PackagedApiIT` (real jar + worker over HTTP); add a sample + expectation, never a second registry |
| Engine, aggregation, statuses (CG-18) or **registering any new rule** | `docs/architecture/ANALYSIS_ENGINE.md`; `core.engine`: add the rule to `RuleRegistry.standard()` only; prerequisites, dedup, order and limitations are the engine's job; sample `fixtures/engine-results.example.json`; `superpowers:test-driven-development` |
| REST API, HTTP errors, CORS, packaging (CG-17) | `backend/api/README.md`; permit only in `WorkerManager` (fail closed), never `@RequestBody` (uncapped, logs source), worker jars in `worker/lib`; packaged check = `PackagedApiIT` (runs in `verify`); `superpowers:test-driven-development`, `security-review` |
| Frontend ↔ API client (CG-29) | `backend/api/README.md` "Handoff to CG-29" (base URL, status handling, timing, CORS port) + `frontend/README.md` |
| Worker/IPC/limits (CG-15, CG-17) | `backend/analyzer-worker/README.md` (launcher, flags, isolation limits, benchmark); `WorkerLauncher.run` → `Outcome`; tests start real JVMs, stubs in test sources only; never execute submitted code (D-018); `security-review` |
| Contract/DTO/rule-ID work | `docs/architecture/API_CONTRACT.md` (v1 frozen) + `fixtures/`; Java `core/contract`, TS `frontend/src/types/contract.ts` change together; v1 changes need a decision change |
| Before done/commit/PR | `superpowers:verification-before-completion`: `backend/./mvnw -B verify`, `frontend/npm run lint && npm test && npm run build` |
| Review a change/PR | `ponytail-review` or `code-review`; security-sensitive (worker, input limits) `security-review` |
| Final release / Moodle package (CG-22) | `docs/delivery/RELEASE_CHECKLIST.md` + `CG-22_RELEASE_EVIDENCE.md`; package outside repo from a verified `main` commit (`git archive`/`git show`, never rebuild artifacts), manifest with SHA-256; on Windows `scripts/system_test.py` can't launch bare `mvnw.cmd`: run `./mvnw -B verify` first, then `--skip-build --no-docs`; tag/release only a merged commit; receipts stay private |
| Branch ready | `superpowers:finishing-a-development-branch` + CONTRIBUTING.md; CI green mandatory, human review optional (A-055a); no direct/force push; never merge autonomously |
| Architecture questions or diagram/README edits (CG-20) | `graphify` if `graphify-out/` exists, else `docs/architecture/ARCHITECTURE.md`; diagrams = `docs/architecture/diagrams/*.mmd` (source) + `.svg` (export, regenerate with its "Editing the diagrams" command); describe only what is on `main` |

Attribution: commits/PRs use the plain-text AI-assistance line set in `.claude/settings.json` (`attribution`), not an AI `Co-Authored-By` trailer; author = the human member's own GitHub-linked identity; keep genuine human co-author trailers; never rewrite history. See CONTRIBUTING.md "Commit authorship and AI-use disclosure".

Roles: M1 Amr = Team Leader & Core Backend Developer (all M1 tasks retained); M2–M4 per CONTRIBUTING.

Build facts: `JAVA_HOME` must be JDK 21 (enforcer rejects others); Maven wrapper only; Node ≥22.22 (react-router 8); CI = `.github/workflows/ci.yml` (`backend`, `frontend`) + `baseline-validation.yml` (`validate-baseline`).

Read and follow [AGENTS.md](AGENTS.md) in full before edits. It is the canonical shared AI policy. Read README.md and PROJECT_STATUS.md, then the decision register, specification, architecture, relevant sprint/task and test plan. Use the exact Jira issue assigned by the human. Ask only for genuinely missing permissions/identity/approval or material conflicts; do not ask the user to repeat documented decisions.

**Initial bootstrap:** CG-13 is the first authorized implementation issue, but only when the user requests it. A package upload/initial PR does not by itself complete CG-13. Do not create app code, make network/browser changes, push, merge or update Jira beyond the authorized task. If you are asked to bootstrap GitHub, follow docs/delivery/BOOTSTRAP_GUIDE.md and the separate operator prompt. Do not touch ClearQuery.

Use actual tooling and tests, not speculative success. Never self-approve, bypass required CI checks, or push directly/force-push to `main`; human review is optional (A-055a). Follow CONTRIBUTING.md for branch names and PR workflow.
