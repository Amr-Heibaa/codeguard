# CG-21 / S1-CH12-009 handoff: Part A only

## Task and repository state

- Issue: CG-21, Chapter 12 Contribution & Consolidation. This change covers the Part A contribution only.
- Owner: M1 (Amr). Reviewer: M3 (George).
- Branch: `docs/cg-21-test-planning`, from `origin/main` at `45430fe` (after CG-17)
- Due: Part A on 16 December 2026, consolidation on 17 December 2026 (Africa/Cairo)
- Live Jira, 15 December: To Do. The issue allows Part A drafting to start now; CG-31, CG-41 and CG-51 gate consolidation only. Jira was read and not changed.

## Scope

| Section | Pages | Covered |
| --- | --- | --- |
| 12.1 | 355-356 | Purpose of planning, Table 12.1, authorship and review |
| 12.2-12.5 | 356-358 | Introduction, feature description, assumptions, test approach, suite structure |
| 12.6 | 358-361 | Test beds, separate laboratory, preparation, purchase justification (Table 12.2) |
| 12.7, 12.7.1 | 361-363 | Simple strategy and its limits, multicycle strategy, Figure 12.1 |
| 12.7.2 | 362-366 | Six parameters of a test cycle, including the 90% goal example |

Part A stops at the 12.7.3 heading on p. 366, where Part B (CG-31) begins.

## Files

- `CG-21_Test_Planning_Summary.docx`: one A4 page, Calibri 11 pt body, page citations
- `CG-21_Test_Planning_Slides.pptx`: five editable 16:9 slides with speaker notes and page sources; about 9 minutes
- `HANDOFF.md`

## Source verification

- PDF part 1 (all 10 pages) and part 2 (pages 1-2) were rendered and read as images, because the text layer holds only a watermark.
- The section list, the nine plan parts, the six cycle parameters, the 90 / 70 / 7 / 23% example and the page citations were compared with those pages.
- The cycle diagram on slide 4 is a simplified original drawing of the idea in Figure 12.1. Its bar heights are illustrative.
- Second AI-assisted check against the VitalSource edition, pp. 355-366, read in the browser: numbers, section boundaries and page citations matched. Four wording corrections followed: third-party "equipment" (p. 357), no claim that management asks for justifications (p. 359), the Table 12.1 label "Scheduling and milestones" (p. 356), and a speaker note that slide 4 omits the revert loops of Figure 12.1 (p. 363). This is not a human review.
- The repository contains no book pages, images or PDFs.

## Validation evidence

| Check | Result |
| --- | --- |
| DOCX in Microsoft Word | PASS: 1 page, 732 words; exported to PDF and inspected |
| PPTX in Microsoft PowerPoint | PASS: 5 slides; exported to PDF, every slide inspected, one crowded card fixed on slide 3 |
| Speaker notes | Present on all 5 slides (141-256 words each, with sources) |
| `validate.py` (DOCX and PPTX) | PASS |
| Privacy scan of package XML | No e-mail addresses, no embedded media |
| `python scripts/validate_baseline.py` | PASS |

SHA-256:

- Summary DOCX: `5a79784a943acc0cab95ad6e953a400c6de5909b0fbc2a77f41840efdc6e05df`
- Slides PPTX: `9dcd19de0dbe9fcbc7e0a507b9dd1e1399cb7cc242818af92084b276bfddfec6`

## Consolidation (20 December 2026)

Branch `docs/cg-21-chapter-12-consolidation` from `origin/main` at `68eea06`. Live Jira (read only, not changed): CG-21 In Progress; CG-31, CG-41 and CG-51 Done; their PRs #15/#42, #43 and #12 are merged.

| File | Content |
| --- | --- |
| `CG-21_Chapter12_Consolidated_Summary.docx` / `.pdf` | Exactly four A4 pages (Word: 4 pages, 2,777 words), one page per part, Part A's styles; tables for the six cycle parameters, bins, three-cycle thresholds, productivity rates, FR-ATM example and the eight tool criteria; references [1] book, [2] IEEE 829-1983 |
| `CG-21_Chapter12_Consolidated_Slides.pptx` | 19 slides on Part A's theme and layout: title, agenda with speaker allocation, A 3-6 (Amr), B 7-10 (Sayed), C 11-14 (George), D 15-18 (Abdallah), close with references. Notes on every slide: speaker, sources with pages, suggested time (about 34 min), handover lines at 2, 6, 10, 14, 18; fade transitions |

How it was built: Part A slides kept; B and C content slides copied onto Part A's layout with their colours mapped by RGB (their themes order the accents differently); Part D's four slides rebuilt in Part A's style, because its deck uses another design and canvas. Part D content was re-checked against printed pp. 391-403 (rendered privately, not committed).

Two defects in the Part C deck were found and fixed in the copy: PowerPoint refused to open it (doubled `<a:pPr>` in text paragraphs and an `adj` guide on diamond shapes; `validate.py` passes both). The same markup repair is applied to the original `cg-41` deck (21 elements removed; slide text identical before and after, now opens in PowerPoint).

| Check | Result |
| --- | --- |
| Word page count / PDF export | 4 pages; PDF 4 pages, inspected |
| PowerPoint open and export | 19 slides, every slide exported and inspected; title wrap and bin colours fixed |
| `validate.py` DOCX and PPTX | PASS |
| Privacy scan | No e-mail addresses, no media, empty author fields |

SHA-256: summary DOCX `45f2d5ac467e2f1d00c32f3c58443e73c890c090353bbc06520ffabdcaad62f7`, PDF `7c312548caa12bacae2aed81abcc83f025c81d84da3b7fd669459c19480fab1d`, slides `5964f7def741daadf0f9b2b6ed16cd939ec4c0cc8aeea5ff61f60c8702700aba`.

Second pass (20 Dec): Parts A-C re-checked against printed pp. 356, 364, 368, 370, 373-376, 380, 383, 385-386 and 390 (Tables 12.1, 12.3-12.6, 12.9, 12.11-12.12, Figure 12.2); two wording corrections (hardware entry criterion is the DVT plan with results, p. 368; "most" organizations build their own tools, p. 392). `humanizer` pass on the new prose and notes; one staged sentence rewritten. Timing checked: 8 + 7 + 7 + 8 + 4 = 34 min.

Known limits: nobody has rehearsed the deck yet; the times assume about 34 minutes, so trim to fit the university slot.

## Pending

- Owner read-through and rehearsal; optional peer source check by M3 (A-055a)
- Required CI checks and merge by an authorized human
- Team rehearsal of the 19-slide deck, then reviewer (M3) acceptance before Done
- CG-21 stays open until consolidation is accepted

## AI-use disclosure

Claude Code assisted with reading the rendered pages, drafting and editing the wording, building the files and checking them. The author is responsible for the content.
