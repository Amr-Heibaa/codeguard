# Project presentation and demo

CG-50 (T38) is the project presentation and release-candidate demo package. It is separate from the Chapter 12 presentation.

| Artifact | Purpose | Current state |
|---|---|---|
| `CG-50_CodeGuard_Project_Presentation.pptx` | Editable 12-slide project presentation | Validated and opened in PowerPoint; slide 12 updated after recording |
| `CG-50_CodeGuard_Demo.mp4` | Narrated 5:43 walkthrough of the running release candidate (`main` @ `bc78e8d`) | Recorded and verified (full decode, audio, readability); narration is a synthetic Windows voice |
| `demo-exports/` | HTML and JSON reports downloaded during the recording | Opened and checked against the shown analysis |
| `CG-50_DEMO_SCRIPT.md` | Setup, narration and reproducible walkthrough | Used for the recording |
| `CG-50_RELEASE_EVIDENCE.md` | Hashes, verification results, build evidence and limitations | Observed results only |
| `HANDOFF.md` | What M2 must check before accepting | Pending M2 |
| `recording/` | Recorder, narration and mux scripts that produced the MP4 | Reproducible with Playwright, FFmpeg and Windows System.Speech |

CG-50 is not Done until M2 replays the MP4 with sound, checks the exports and slide claims, and PR #45's required checks are green.

Keep university-owned materials, private Jira data, submission receipts and personal information out of this public directory.
