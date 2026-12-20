# CG-50 presentation and demo evidence

Status: **artifacts complete; awaiting M2 review. Not accepted, not merged, not Done.**

## Task and gates

- Issue: CG-50 / T38, Prepare Project Presentation & Demo Video
- Owner / reviewer: M4 / M2
- Due date: 19 Dec 2026
- Branch: `docs/cg-50-presentation`, merged with `origin/main` at `bc78e8d` on 20 Dec 2026
- Blockers: CG-42 and CG-49. Both merged on GitHub (CG-49 PR #41, 19 Dec; CG-42 PR #44, 20 Dec).
- Live Jira, read on 20 Dec 2026 (read-only, nothing changed): CG-42 **Done** (resolution Done), CG-49 **Done** (resolution Done), CG-50 To Do.

## Source evidence reused

| Source | Claim used |
|---|---|
| `docs/testing/TEST_EXECUTION_REPORT.md` | Candidate `a04933b6aa96`; 64/64 planned cases passed; 79 passed RTM rows; 21 rules; 1,000-line first/median/max 519/525/538 ms on the declared Apple M3 environment; release recommendation |
| `docs/testing/system-test-results.json` | Raw CG-42 machine-readable evidence |
| `docs/testing/CG-49_EVIDENCE.md` | Real integrated walkthrough; nine findings with 0 syntax, 2 variable, 2 logic and 5 quality; 21/21 rules |
| `docs/user-guide/USER_GUIDE.md` | Workflow, input limits, partial results, stale-result prevention, export behavior and limitations |
| `docs/design/DESIGN_DOCUMENTATION.md` | Request lifecycle and state design |
| `docs/architecture/ARCHITECTURE.md` | Process architecture, trust boundaries and constraints |
| `docs/architecture/RULE_CATALOG.md` | Frozen 21-rule split and D-047/D-059 thresholds |

## Release candidate

The demo ran `main` at `bc78e8d`. `git diff 68eea06 bc78e8d -- backend frontend` is empty, so the application code matches the CG-42 merge base, and CG-42's tested candidate `a04933b6aa96` is an ancestor of `main`. The API ran from the JAR that this session's `mvnw verify` built (`backend/api/target/api-0.1.0-SNAPSHOT.jar`, JDK 21.0.13). The UI ran from `npm run dev` on `localhost:5173`. Only the built-in synthetic sample and `samples/` files were used.

## Artifacts

Superseded on 20 Dec by CG-22: the deck and MP4 lost their review-status wording; current hashes are in `docs/delivery/CG-22_RELEASE_EVIDENCE.md`.

| Artifact | Bytes | SHA-256 |
|---|---:|---|
| `CG-50_CodeGuard_Project_Presentation.pptx` | 229,804 | `c28e628a133e7e5f9c23284833a3122007e243cc1f3d1b281def6329549cecc7` |
| `CG-50_CodeGuard_Demo.mp4` | 18,113,371 | `4a5901e81ec5096869eb60f311d39c849fe91662444e240edc60be56fe64903d` |
| `demo-exports/Sample-codeguard-report.html` | 6,422 | `f58465b85fa0a481a44562968657b4d133896b98e5e613580ebf4287b29ba3b5` |
| `demo-exports/Sample-codeguard-report.json` | 7,378 | `e5679d83c0d8a6dfe40de1c8a8faa43e1cfdabc2a88d20f908632b1e3c63097f` |

`recording/` holds the scripts and narration text that produced the MP4 (see "How the MP4 was made").

## Deck change

One confirmed issue fixed: slide 12 still said the environment had no MP4 recorder. It now reads "Recorded: CG-50_CodeGuard_Demo.mp4 (5:43, narrated). Not Done until M2 replays and accepts it." The slide 12 speaker note was adjusted to match. The edited deck passed `validate.py --original` and opened in desktop PowerPoint as 12 slides. Slide 12 was re-rendered and checked. No other slide changed.

## How the MP4 was made

Everything was already on this machine, so nothing was downloaded or installed. The earlier OBS/FFmpeg `winget` attempts belonged to another machine. Here an FFmpeg 9.0.2 build was already present.

1. The reviewed script was read by the Windows built-in synthetic voice (System.Speech, Microsoft Zira Desktop), one WAV per segment (`recording/tts.ps1`, text in `recording/narration/`). The voice is synthetic, not a human recording, and the title card says so.
2. Playwright 1.66.1 drove the cached Chromium against the running UI and API and recorded a 1280×720 WebM (`recording/record.cjs`). Every click, upload, analysis and download went to the real application. Each segment holds the screen until its narration ends, and segment start times were logged to `recording/timeline.json`.
3. FFmpeg upscaled the video to 1920×1080 (Lanczos), placed each narration WAV at its segment's start, normalized loudness, and encoded H.264/AAC MP4 (`recording/mux.py`).
4. After the slide 12 fix, the static closing-slide image was overlaid from 5:23.5 to the end. Frame checks around the switch show no frame with the old slide text. Audio was copied unchanged.

The host's Kaspersky antivirus injects a script request (`gc.kes.v2.scr.kaspersky-labs.com`) into pages it sees. The recorder blocked that host. CodeGuard itself made no request outside `localhost`/`127.0.0.1`.

The first capture letterboxed the 1280×720 page in a 1920×1080 frame, which left the text too small. It was discarded and re-recorded at native size, then upscaled.

## Demo coverage (observed in the recording and the recorder log)

| Time | Shown | Observed result |
|---|---|---|
| 0:00 | Title card | Commit `bc78e8d`, URLs, synthetic-voice disclosure |
| 0:25 | Scope and safety | Editor with no result |
| 0:51 | Upload, edit, validation | `CorrectedVariables.java` uploaded; line and KiB counters; comment typed and removed; `bad.txt` shows "File name must be a plain Java identifier ending in .java, for example Main.java." and Analyze is disabled; valid name restored |
| 1:35 | Built-in sample | `COMPLETE`, 9 findings in `Sample.java` |
| 2:04 | Dashboard | By category: Syntax 0, Variables 2, Logic 2, Quality 5. HIGH filter: 1 of 9; Logic: 2 of 9; Quality: 5 of 9. LOG-07 "Division by zero" details (HIGH, Definite, line 17 col 16, suggested fix); Show in editor |
| 2:45 | Rules | API catalog, 21 rules (`GET /api/v1/rules` returned 21), thresholds column |
| 3:17 | Partial result | `MissingSemicolon.java` → `PARTIAL`, 1 finding, CRITICAL `SYN-01` line 3 col 23, limitations, 18 rules listed as not run |
| 3:47 | Stale-result prevention | Editing the source removed the result; on Reports, Download HTML and Download JSON were disabled with "No current result to report" |
| 4:10 | Exports | Sample re-analyzed; report preview; HTML and JSON downloaded, then each opened from disk |
| 4:46 | Test evidence | Deck slide 9 (CG-42 figures) |
| 5:24 | Close | Corrected deck slide 12 |

All four categories appear: syntax (`SYN-01`), variables (`VAR-01`), logic (`LOG-03`, `LOG-07`), quality (`QUAL-02`, `QUAL-06`).

## Final verification record

| Check | Actual result |
|---|---|
| Final release commit | `main` @ `bc78e8d` (app code identical to `68eea06`) |
| PPTX | 12 slides; `validate.py --original`: all passed; opened in desktop PowerPoint; slide 12 re-rendered and reviewed |
| MP4 container/streams | `ffprobe`: H.264 1920×1080, 30 fps; AAC 48 kHz mono; 342.8 s (5:43) |
| Full playback | `ffmpeg -i CG-50_CodeGuard_Demo.mp4 -f null -` decoded the whole file with no errors |
| Audio | `volumedetect` mean −16.4 dB, max −1.5 dB; `silencedetect` (−40 dB, 4 s): no silent gaps |
| Intelligibility | Windows speech recognition transcribed 2:04 to 2:29 as "The dashboard derives its counts from the current result filtering to high severity shows one finding filtering by logic shows two and quality shows five…", which matches the script. A human listen remains part of M2 review |
| UI readability | Frames at 0:40, 1:10, 1:50, 2:20, 3:00, 3:30, 4:00, 4:30 and the end inspected at full size: badges, rule IDs, locations and report text legible |
| HTML export | Opened from disk; no `<script>` tags and no external `src`/`href`; shows `COMPLETE`, all 9 findings and rule statuses |
| JSON export | v1 result: `status` COMPLETE, `fileName` Sample.java, 9 `defects` (VAR-01, LOG-03, LOG-07, QUAL-02, QUAL-06), 21 `ruleStatuses` |
| Exports match the shown analysis | Yes: same file, status and counts as the screen at 4:10 |
| PR required checks | Recorded in PR #45 after push |
| M2 reviewer acceptance | **Pending** |

## Local build evidence (20 Dec 2026, Windows, JDK 21.0.13, Node 24.14.1)

| Command | Exit | Actual result |
|---|---:|---|
| `./mvnw -B -ntp clean verify` (run in parallel with the frontend build and PowerPoint) | 1 | `PackagedApiIT.duplicateDocumentationAndNamingCasesRunThroughTheRealApi` got 504 `ANALYSIS_TIMEOUT` (10 s worker limit); every other suite passed |
| `./mvnw -B -ntp clean verify` (alone, no other load) | 0 | BUILD SUCCESS; core 495, worker 14, API unit 43, API integration 40 tests; 0 failures, errors or skips |
| `npm ci` | 0 | 127 packages |
| `npm run lint` | 0 | oxlint passed |
| `npm test -- --run` | 0 | 15 files, 178 tests passed |
| `npm run build` | 0 | Built, with the existing chunk-size warning |
| `python scripts/validate_baseline.py` | 0 | See PR #45 |

No application code changed between the two Maven runs. The timeout happened only while other CPU-heavy work was running, so this report treats it as host load, not a regression. It does show that the 10-second worker limit can fail when the machine is busy. Node 24.14.1 meets the `>=22.22.0` requirement.

## AI disclosure

OpenAI Codex assisted with the first draft: repository inspection, evidence reconciliation, presentation authoring, validation planning and demo-script drafting. Claude Code assisted with this finalization: the Jira read, the recording scripts, the synthetic narration, the MP4 and export verification, the slide 12 fix and these records. A human author must review the slides, narration, recording and artifact references and remains responsible for the submission.

## Reviewer handoff

See `HANDOFF.md`.
