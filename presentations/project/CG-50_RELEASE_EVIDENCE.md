# CG-50 presentation and demo evidence

Status: **review draft; not accepted, not merged, not Done**

## Task and gates

- Issue: CG-50 / T38 — Prepare Project Presentation & Demo Video
- Owner / reviewer: M4 / M2
- Due date: 19 Dec 2026
- Branch: `docs/cg-50-presentation`
- Base: `68eea06554a0a5528462eac876af0370f7c55a47` (`origin/main`, merge of CG-42 PR #44)
- Blockers: CG-42 and CG-49
- GitHub evidence: CG-49 PR #41 merged 19 Dec 2026; CG-42 PR #44 merged 20 Dec 2026
- Live Jira: unavailable in this session because the existing Jira browser window could not be restored by the available automation. Jira Done state is therefore **unverified** and remains a finalization gate.

## Source evidence reused

| Source | Claim used |
|---|---|
| `docs/testing/TEST_EXECUTION_REPORT.md` | Candidate `a04933b6aa96`; 64/64 planned cases passed; 79 passed RTM rows; 21 rules; 1,000-line first/median/max 519/525/538 ms on the declared Apple M3 environment; release recommendation |
| `docs/testing/system-test-results.json` | Raw CG-42 machine-readable evidence |
| `docs/testing/CG-49_EVIDENCE.md` | Real integrated walkthrough; nine findings with 0 syntax, 2 variable, 2 logic and 5 quality; 21/21 rules; real screenshots |
| `docs/user-guide/USER_GUIDE.md` | User workflow, input limits, partial results, stale-result prevention, export behavior and limitations |
| `docs/design/DESIGN_DOCUMENTATION.md` | Implemented request lifecycle, state design and editable Mermaid diagrams |
| `docs/architecture/ARCHITECTURE.md` | Process architecture, trust boundaries and constraints |
| `docs/architecture/RULE_CATALOG.md` | Frozen 21-rule split and D-047/D-059 thresholds |

The deck does not treat the CG-49 nine-finding walkthrough as a permanent expected result. The demo script requires narration to follow the current screen if a later release differs.

## Artifact status

| Artifact | Verification | State |
|---|---|---|
| `CG-50_CodeGuard_Project_Presentation.pptx` | 12-slide package/layout validation, full-size render review, and PowerPoint open/editability check | Draft complete; SHA-256 `e1b936046d275d4b032009d64e7723f40bc4ec6cb309d875b51522109ba2c0d0` |
| `CG-50_DEMO_SCRIPT.md` | Steps and narration reconciled with merged user guide, rule catalog and test report | Draft complete |
| `CG-50_CodeGuard_Demo.mp4` | Full playback, 1920×1080 readability, audio presence/intelligibility, step coverage, opened exports | **Blocked; file not created** |
| HTML and JSON downloaded during final recording | Open, compare with shown analysis, record SHA-256 | Pending final recording |

## Actual local build evidence

Environment observed on 20 Dec 2026:

- Windows host
- Temurin `java` on `PATH`: 21.0.13.1
- Inherited `JAVA_HOME`: JDK 17.0.21, which the Maven Enforcer correctly rejected
- Node / npm: 22.15.0 / 10.9.2; Node is below the repository requirement of 22.22.0

Observed commands and results:

| Command | Exit | Actual result |
|---|---:|---|
| `.\\mvnw.cmd -B -ntp verify` with inherited JDK 17 `JAVA_HOME` | 1 | Expected Maven Enforcer rejection; Java 21 is required |
| `.\\mvnw.cmd -B -ntp verify` with process-local Temurin 21 `JAVA_HOME` | 0 | `BUILD SUCCESS`; API unit 43, packaged API integration 16, variable-workspace integration 24; zero failures/errors/skips in those reported suites |
| `npm ci` | 0 | 127 packages installed; npm reported the Node engine mismatch and two existing audit findings (one moderate, one high) |
| `npm run lint` | 0 | ESLint passed |
| `npm test -- --run` | 0 | 15 files and 178 tests passed |
| `npm run build` | 0 | Production build passed with the existing chunk-size warning |

The Maven verification used Java 21. The frontend commands used Node 22.15.0, below the pinned 22.22.0 requirement, so these local frontend results are supporting evidence rather than the release-signoff environment. Local counts support the draft walkthrough only; CG-42 remains the source for release figures.

## Recording blocker

No approved MP4 recording or transcoding tool is installed. Checks found no FFmpeg, OBS Studio, VLC or HandBrake CLI. The bundled browser runtime can capture a real browser walkthrough to WebM, but it cannot create the required narrated MP4 or verify an audio track. Installing or downloading a new recorder/transcoder would expand the toolchain beyond the authorized repository dependencies and requires M1 approval.

Because of this blocker, no placeholder, mock animation or silent renamed WebM is committed as the required video. CG-50 must remain open.

## Final verification record

Complete these fields only with observed results:

| Check | Actual result |
|---|---|
| Final release commit/tag | Pending |
| PPTX slide count and full render review | 12 slides; package integrity passed; automated layout findings: 0; full-size renders reviewed after repairs to title spacing, connectors, contrast, clipping and screenshot embedding |
| PowerPoint open and editability spot check | Passed 20 Dec 2026: opened from disk in desktop PowerPoint as 12 slides; status reported accessibility “Good to go”; slide shapes were selectable and all slides carried notes |
| MP4 duration / dimensions / frame rate | Pending |
| MP4 audio track and audible narration | Pending |
| Full playback from start to finish | Pending |
| HTML export filename / bytes / SHA-256 | Pending |
| JSON export filename / bytes / SHA-256 | Pending |
| Export contents match recorded analysis | Pending |
| PR required checks | Pending |
| M2 reviewer handoff / acceptance | Pending |

## AI disclosure

OpenAI Codex assisted with repository inspection, evidence reconciliation, presentation authoring, validation planning and demo-script drafting. A human author must review the slides, narration, recording and final artifact references and remains responsible for the submission.

## Reviewer handoff

M2 should verify slide claims against the cited merged files, read every slide at presentation size, replay the full MP4 with sound, reproduce the demo steps, open both exported files, and confirm the video contains no mock or private material. Do not accept or mark CG-50 Done until the MP4 exists, all final verification fields are completed, required PR checks are green and review threads are resolved.
