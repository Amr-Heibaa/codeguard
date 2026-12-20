# CG-22 final release evidence

Status: **package prepared and verified; Moodle upload, receipt, Jira and reviewer acceptance pending (human gates).** Not Done.

## Gates (read 20 Dec 2026, ~22:45 Cairo; Jira read-only, nothing changed)

| Blocker | Live Jira | GitHub |
|---|---|---|
| CG-20 | Done | PR #37 merged |
| CG-21 | **In Progress** | PR #46 merged |
| CG-32 | Done | PR #40 merged |
| CG-50 | **To Do** (re-read ~23:07 Cairo) | PR #45 merged |

CG-21 and CG-50 are merged but not Done in Jira. CG-22 cannot be Done, and the GitHub release is not published, until their owners close them.

## Release source

- Release commit: `main` @ `04f0108d08948afbaf904ca6f73b51f74e2a278c` (PR #45).
- `git diff a04933b 04f0108 -- backend frontend scripts` is empty: the application is the candidate CG-40/42 tested (64/64 PASS, `docs/testing/TEST_EXECUTION_REPORT.md`).
- RTM: 79 rows (45 FR, 12 NFR, 22 official checklist), all PASSED. No open GitHub issues; no Critical/High release bug recorded.

## Independent clean start (Windows 11, JDK 21.0.13, Node 24.14, Python 3.12)

Fresh `git clone` of `main` into a temp folder, nothing reused from the working copy. Commands ran one after another.

| Command | Result |
|---|---|
| `python scripts/validate_baseline.py` | exit 0: 60 decisions, 40 tasks, 70 links, 45 FR + 12 NFR + 22 checklist, 64 scenarios |
| `cd backend && ./mvnw -B -ntp verify` | exit 0, BUILD SUCCESS, 2:50 min; tests 495 + 14 + 43 + 40 IT (incl. `PackagedApiIT` 16, `VariableWorkspaceIT` 24), 0 failures/errors/skips |
| `npm ci`, `npm run lint`, `npx vitest run`, `npm run build` (via `system_test.py`) | all exit 0 |
| `python scripts/system_test.py --skip-build --no-docs` | exit 0; packaged API up in 2.8 s, 21 rules; **58 PASS, 0 FAIL, 6 NOT RUN** |

The 6 NOT RUN are the UI cases TC-043, TC-052–056: Vitest passed (exit 0) in the first run, but `--skip-build` does not map them to a saved report. They passed at the RC in CG-40. TC-063 on this host: 1,000 lines first 1,429 ms, median 1,416 ms, max 1,449 ms (target 5,000 ms).

Runner note: on Windows the script's first run could not launch bare `mvnw.cmd` (exit 127, before Maven started). Maven was then run directly as above. Not a product defect.

Security and resource gates (TC-044/045/046/050/051, limits 128 KiB / 5,000 lines / one analysis, no execution or persistence) passed in this run; TC-049 timeout is covered by the JUnit real-process tests in the same `verify`.

## Submission package (outside the repository, private)

Folder `CodeGuard_Final_Submission` on the release manager's Desktop: `Submission 1 - Chapter 12`, `Submission 2 - Project`, and `Reference - Do Not Upload` (manifest and editable DOCX). The ZIPs are `git archive` of this PR's head; their SHA-256 hashes are in the private `MANIFEST.md` only, since the source ZIP contains this file.

| Artifact | Bytes | SHA-256 | Opened / checked |
|---|---:|---|---|
| Demo video (`presentations/project/CG-50_CodeGuard_Demo.mp4`) | 17,400,443 | `cf99ef352c38176be3a145ed2b0af5fefc21c3e4e958c90c5ee50f6957230013` | full FFmpeg decode, no errors; 5:43, 1920x1080 H.264 + AAC |
| Project deck (`CG-50_CodeGuard_Project_Presentation.pptx`) | 229,637 | `ac3fd31be9045a145ba489a1ffea8da40d5803562825c692f7f2c9256f6a0df0` | opened in PowerPoint, 12 slides; slides 1 and 12 re-rendered |
| Chapter 12 summary PDF (CG-21) | 322,981 | `7c312548caa12bacae2aed81abcc83f025c81d84da3b7fd669459c19480fab1d` | 4 pages |
| Chapter 12 summary DOCX (CG-21, reference only) | 18,652 | `45f2d5ac467e2f1d00c32f3c58443e73c890c090353bbc06520ffabdcaad62f7` | opened in Word, 4 pages |
| Chapter 12 deck (CG-21) | 99,483 | `5964f7def741daadf0f9b2b6ed16cd939ec4c0cc8aeea5ff61f60c8702700aba` | opened in PowerPoint, 19 slides |

### CG-22 correction to CG-50 artifacts

Obsolete review-status wording was removed; nothing else changed and nothing was re-recorded:
- Deck slide 1: dropped "CG-50 review draft" and "[Live Jira and final MP4 verification remain open.]"; its note no longer says the draft is not accepted.
- Deck slide 12: dropped "Not Done until M2 replays and accepts it."; its note now reads "Close with the release handoff checks."
- Video: the static closing-slide image (5:23.5 to end) was replaced with the corrected slide 12 render; video re-encoded (H.264, CRF 18), audio copied unchanged, duration unchanged.
These supersede the deck and MP4 hashes listed in `presentations/project/CG-50_RELEASE_EVIDENCE.md`. Removing the wording does not mean CG-50 is accepted: live Jira still shows CG-50 To Do.

### UI cases TC-043, TC-052–056

The latest run on Windows recorded them as NOT RUN: the frontend suite passed (`npx vitest run`, exit 0) in the first pass, but the `--skip-build` rerun has no saved Vitest report to map to case IDs. Their case-level PASS evidence is the CG-40 run at `a04933b` (`docs/testing/TEST_EXECUTION_REPORT.md`), and the frontend code is unchanged since then (`git diff a04933b 04f0108 -- frontend` is empty). CI `frontend` on PR #47 also ran lint, tests and build green.

## CI (PR #47)

`validate-baseline`, `backend` and `frontend` passed on the first push. No reviewer approval yet.

## Remaining human actions

1. Upload to Moodle with the authorized account before 20 Dec 23:59 Cairo; keep the receipt privately (not in Git).
2. CG-21 and CG-50 owners move their issues to Done; George (M3) reviews CG-22.
3. Merge this PR after green checks; then tag the merge commit and publish the GitHub release.
4. Confirm 21 Dec attendance of all five registered members. Chapter speakers: A Amr, B Sayed, C George, D Abdallah; the fifth member's discussion role is not documented and must be agreed.
