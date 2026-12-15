# CG-31 / S1-CH12-019 handoff

## Task and repository state

- Issue: CG-31, Chapter 12 Contribution - Part B, Test Execution and Test Cycles
- Owner: M2 (Sayed)
- Reviewer: M4 (Abdallah); acceptance by M1 (Amr)
- Branch: `docs/cg-31-test-execution`
- Base: `origin/main` at `cc60fbe` (after CG-15)
- Due date: 16 December 2026, Africa/Cairo
- Blockers: none (live Jira, 15 Dec: "WAITS FOR: None"). CG-31 gates CG-21 consolidation.
- Live Jira status at start: To Do

## Scope

Part B per `docs/delivery/CHAPTER_12_PLAN.md`: Sections 12.7.3 to 12.7.6, printed pp. 366-377.

| Section | Pages | Covered |
| --- | --- | --- |
| 12.7.3 Preparing for first test cycle | 366-368 | Defect life cycle (5 states), assignment of test cases, entry criteria (Table 12.3, 14 conditions, 5 groups), cross-functional review |
| 12.7.4 Selecting test cases for final test cycle | 369-371 | Red/yellow/green/white bins, 3-step procedure, Remark 2 |
| 12.7.5 Prioritization of test cases | 371-372 | Principles and priorities for cycles 1, 2 and 3 |
| 12.7.6 Details of three test cycles | 372-377 | Goals, assumptions, execution, revert/extension, actions (Tables 12.4, 12.5), exit criteria, Remarks 3-6, three-cycle advice |

Stopped at the 12.8 Test Effort Estimation heading on p. 377 (Part C, CG-41). The end of 12.7.2 at the top of p. 366 belongs to Part A.

## Files

- `CG-31_Test_Execution_Summary.docx`: original one-page English summary (A4, Calibri 11 pt body), with a threshold table for the three cycles
- `CG-31_Test_Execution_Slides.pptx`: five editable 16:9 slides with speaker notes (Notes and Sources with page numbers on every slide)
- `HANDOFF.md`

Slides: 1 title, 2 before cycle 1 (defect life cycle, entry criteria), 3 final-cycle selection bins, 4 prioritization per cycle, 5 thresholds per cycle and takeaways. Suggested speaking time is about 8 minutes.

## Source verification

- Read the private source pages visually: PDF part 2 pages 2-10 and part 3 pages 1-3 (printed pp. 366-377). Text extraction returns only the watermark, so pages were rendered to images and read.
- Every number in the summary table and slide 5 was checked against the pages: pass goals 98/99/100%, exit 95/98/98%, revert 20/10/5%, extension thresholds, build cadence, RCA tables 12.4 and 12.5.
- No passages copied; no book pages, images or PDFs are in the repository.

## Validation evidence

| Check | Result |
| --- | --- |
| DOCX opens in Microsoft Word, page count | PASS, `ComputeStatistics`: 1 page, 709 words; exported to PDF and inspected |
| DOCX package and privacy | 17 parts, no folder entries; creator and last-modified-by empty; no e-mail addresses |
| PPTX opens in Microsoft PowerPoint | PASS, 5 slides; every slide has speaker notes (384-1,489 characters) |
| PPTX visual review | PASS, all five slides exported to PDF by PowerPoint and inspected; card heights fixed on slides 2 and 5 after the first render |
| PPTX privacy | No e-mail addresses; creator is the generator name |
| PPTX schema validator (`validate.py`) | NOT RUN: the validator could not load its own XSD files on this Windows machine (path too long). PowerPoint opening and exporting the file is the evidence instead |

SHA-256:

- Summary DOCX: `54637de99e87b0144e49959871b80d697203583debae1886936f513a5772b380`
- Slides PPTX: `f051b66bdd6b09c9ba74e8e02a7311d498dabed047c90c06a2a2140f3a21d58d`

## Acceptance and pending gates

- Done: original summary, editable deck with notes, page references, safe public content, AI disclosure.
- Pending: peer source check by M4, rehearsal, M1 acceptance for consolidation (CG-21), PR CI and merge, Jira update. Do not mark Done before acceptance.

## AI-use disclosure

Claude Code assisted reading the rendered pages, drafting the original wording, building the files and checking them. The author is responsible for the content and completes the source check, rehearsal and acceptance steps.
