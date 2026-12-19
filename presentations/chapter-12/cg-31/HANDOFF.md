# CG-31 / S1-CH12-019 handoff: Part B

## Task and repository state

- Issue: CG-31, Chapter 12 Contribution, Part B: Test Execution and Test Cycles
- Owner: M2 (Sayed). Reviewer: M4 (Abdallah); acceptance by M1 (Amr) for consolidation (CG-21)
- First version: branch `docs/cg-31-test-execution`, merged in PR #15
- This revision: branch `docs/cg-31-align-with-part-a`, from `origin/main` at `62d3656`, to match the conventions of Part A (`../cg-21/HANDOFF.md`)
- Due: 16 December 2026 (Africa/Cairo). CG-31 gates CG-21 consolidation only.

## Scope

Part B per `docs/delivery/CHAPTER_12_PLAN.md`: Sections 12.7.3 to 12.7.6, printed pp. 366-377.

| Section | Pages | Covered |
| --- | --- | --- |
| 12.7.3 Preparing for first test cycle | 366-368 | Defect life cycle (5 states), assignment of test cases, entry criteria (Table 12.3, 14 conditions, 5 groups), cross-functional review |
| 12.7.4 Selecting test cases for final test cycle | 369-371 | Red/yellow/green/white bins, 3-step procedure, Remark 2 |
| 12.7.5 Prioritization of test cases | 371-372 | Principles and priorities for cycles 1, 2 and 3 |
| 12.7.6 Details of three test cycles | 372-377 | Goals, assumptions, execution, revert/extension, actions (Tables 12.4, 12.5), exit criteria, Remarks 3-6, three-cycle advice |

Part B starts at the 12.7.3 heading on p. 366, where Part A (CG-21) stops, and stops at the 12.8 Test Effort Estimation heading on p. 377, where Part C (CG-41) begins.

## Files

- `CG-31_Test_Execution_Summary.docx`: one A4 page, Calibri 11 pt body, page ranges in the section headings, a threshold table for the three cycles, numbered reference
- `CG-31_Test_Execution_Slides.pptx`: five editable 16:9 slides with speaker notes (Notes, suggested time and Sources with page numbers on every slide); about 8 minutes
- `HANDOFF.md`

Slides: 1 title, 2 before cycle 1 (defect life cycle, entry criteria), 3 final-cycle selection bins, 4 prioritization per cycle, 5 thresholds per cycle and takeaways.

## Alignment with Part A (this revision)

- Title slide: same layout as Part A (left-aligned title, same positions for subtitle and the three markers) and the same Reference line at the bottom.
- Speaker notes: "Suggested time" on every slide (1, 2, 2, 1, 2 minutes), the full book citation in every Sources line, and the AI-use line on slide 1.
- Summary: the closing line is now a numbered reference with the same AI-use wording as Part A.
- Accuracy: cycle 3 stops when failures **exceed** 5% (p. 376); the table cell in the summary and on slide 5, and the slide 5 note, said "5%". Corrected to "over 5%".

## Source verification

- PDF part 2 (pages 2-10) and part 3 (pages 1-3), printed pp. 366-377, were rendered and read as images, because the text layer holds only a watermark.
- Second check (20 Dec) of every number and claim in the summary, the slides and the notes against those pages: pass goals 98 / 99 / 100%, exit 95 / 98 / 98%, revert 20 / 10 / over 5% or one crash, extension thresholds (>2 crashes, 20%, +10%; >1 crash, 10%, +5%; none in cycle 3), build cadence, Tables 12.3, 12.4 and 12.5, the bin rules and the priorities per cycle. One correction followed (the 5% above). This is an AI-assisted check, not a human review.
- The repository contains no book pages, images or PDFs.

## Validation evidence

| Check | Result |
| --- | --- |
| DOCX in Microsoft Word | PASS: 1 page, 713 words; exported to PDF and inspected |
| PPTX in Microsoft PowerPoint | PASS: 5 slides; every slide exported and inspected |
| Speaker notes | Present on all 5 slides (92-288 words each, with sources) |
| `validate.py` (DOCX and PPTX) | PASS |
| Privacy scan of package XML | No e-mail addresses, no embedded media, no folder entries |
| `python scripts/validate_baseline.py` | PASS |

SHA-256:

- Summary DOCX: `a5a2f7edc0a54dd488f0019d43cee33e3eaa7984f963cf509182fc77fb170679`
- Slides PPTX: `6603d7d56c444481f8fa259a7f6c5419e61afdd2b5a800c0768998e0357e3a56`

## Pending

- Owner read-through and rehearsal; optional peer source check by M4 (A-055a)
- M1 acceptance and consolidation into the four-page summary and the chapter deck (CG-21)
- CG-31 stays open in Jira until that acceptance

## AI-use disclosure

Claude Code assisted with reading the rendered pages, drafting and editing the wording, building the files and checking them. The author is responsible for the content.
