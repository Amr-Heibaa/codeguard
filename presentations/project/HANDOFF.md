# CG-50 / T38 handoff

- Issue: CG-50, Prepare Project Presentation & Demo Video. Owner M4, reviewer M2.
- Branch / PR: `docs/cg-50-presentation`, PR #45 (draft), merged with `main` at `bc78e8d`.
- Blockers: CG-42 and CG-49 are Done in live Jira (read 20 Dec 2026) and merged on GitHub.
- Jira was read only. CG-50 stays To Do until M2 accepts.

## Files

- `CG-50_CodeGuard_Project_Presentation.pptx`: 12 editable slides with notes
- `CG-50_CodeGuard_Demo.mp4`: 5:43, 1920×1080, H.264/AAC, narrated
- `demo-exports/`: the HTML and JSON reports downloaded in the video
- `CG-50_DEMO_SCRIPT.md`, `CG-50_RELEASE_EVIDENCE.md`, `recording/`

Hashes and every check are in `CG-50_RELEASE_EVIDENCE.md`.

## What M2 should check

1. Play the full MP4 with sound. Confirm the narration is understandable and the UI is readable at normal size.
2. Confirm the video shows upload, editing, the invalid-name message, all four categories, filtering, finding details, the 21-rule catalog, the `PARTIAL` result, the stale-result reset with disabled exports, and both downloads opened.
3. Open both files in `demo-exports/` and compare them with the video at 4:10 (COMPLETE, 9 findings, 21 rule statuses).
4. Check slide claims against `docs/testing/TEST_EXECUTION_REPORT.md` and the other sources listed in the evidence file.
5. Recompute the SHA-256 hashes.

## Known limitations

- The narration is a synthetic Windows voice reading the reviewed script, not a human recording. If the course requires a human voice, record one WAV per `recording/narration/*.txt` file under the same names, list their lengths in `durations.json`, then re-run `record.cjs` and `mux.py` (setup is in the `record.cjs` header). The screen capture is not committed, so the video is re-recorded too.
- After the deck fix, the closing slide (from 5:23.5) is an overlaid image of the corrected slide 12. The rest is the live capture.
- The demo ran on Windows against `main`. CG-42's performance figures belong to its own Apple M3 run.
- One local Maven run timed out in `PackagedApiIT` while the machine was under parallel load. It passed when re-run alone. Details are in the evidence file.
