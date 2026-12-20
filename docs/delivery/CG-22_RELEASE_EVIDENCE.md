# CG-22 final release evidence

Status: **package prepared and verified; Moodle upload, receipt, Jira and reviewer acceptance pending (human gates).** Not Done.

## Gates (read 20 Dec 2026, ~22:45 Cairo; Jira read-only, nothing changed)

| Blocker | Live Jira | GitHub |
|---|---|---|
| CG-20 | Done | PR #37 merged |
| CG-21 | **In Progress** | PR #46 merged |
| CG-32 | Done | PR #40 merged |
| CG-50 | **To Do** | PR #45 merged |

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

Built with `git archive` / `git show` from the release commit; no artifact was rebuilt or edited.

| File | Bytes | SHA-256 | Opened / checked |
|---|---:|---|---|
| `1_CodeGuard_Source_Code.zip` | 2,239,255 | `1ef9c8d2631e76bd49a02a354328ea84affbe1187924d1300c77f0e61bde1efa` | ZIP test OK, 408 entries; whole tree except `presentations/` |
| `2_CodeGuard_Project_Documentation.zip` | 1,875,005 | `9af9db510c2ea0d07a7538dbca8122bb25db01fe38b6214e029cd2abccfa5bb7` | ZIP test OK, 82 entries: README, SECURITY, spec, architecture + diagrams, design, guides, user guide, test plan/report, RTM, decisions, requirements |
| `3_CodeGuard_Demo_Video.mp4` | 18,113,371 | `4a5901e81ec5096869eb60f311d39c849fe91662444e240edc60be56fe64903d` | full FFmpeg decode, no errors; 5:43, 1920×1080 H.264 + AAC |
| `4_CodeGuard_Project_Presentation.pptx` | 229,804 | `c28e628a133e7e5f9c23284833a3122007e243cc1f3d1b281def6329549cecc7` | opened in PowerPoint, 12 slides |
| `5_Chapter12_Four_Page_Summary.pdf` | 322,981 | `7c312548caa12bacae2aed81abcc83f025c81d84da3b7fd669459c19480fab1d` | 4 pages (PyMuPDF) |
| `5_Chapter12_Four_Page_Summary.docx` | 18,652 | `45f2d5ac467e2f1d00c32f3c58443e73c890c090353bbc06520ffabdcaad62f7` | opened in Word, 4 pages |
| `6_Chapter12_Presentation.pptx` | 99,483 | `5964f7def741daadf0f9b2b6ed16cd939ec4c0cc8aeea5ff61f60c8702700aba` | opened in PowerPoint, 19 slides |

MP4 and project PPTX hashes equal those in `presentations/project/CG-50_RELEASE_EVIDENCE.md`.

Known, left as is: the project deck (slides 1 and 12) and the video's closing slide still carry CG-50 review-status wording ("review draft", "Not Done until M2 replays and accepts it"). It is accurate and is CG-50's (M4) work; any change is the team's call.

Official file-naming rules are in the private brief; filenames above are descriptive and may be renamed without changing content.

## Remaining human actions

1. Upload to Moodle with the authorized account before 20 Dec 23:59 Cairo; keep the receipt privately (not in Git).
2. CG-21 and CG-50 owners move their issues to Done; George (M3) reviews CG-22.
3. Merge this PR after green checks; then tag the merge commit and publish the GitHub release.
4. Confirm 21 Dec attendance of all five registered members. Chapter speakers: A Amr, B Sayed, C George, D Abdallah; the fifth member's discussion role is not documented and must be agreed.
