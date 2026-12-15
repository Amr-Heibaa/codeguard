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
- The repository contains no book pages, images or PDFs.

## Validation evidence

| Check | Result |
| --- | --- |
| DOCX in Microsoft Word | PASS: 1 page, 732 words; exported to PDF and inspected |
| PPTX in Microsoft PowerPoint | PASS: 5 slides; exported to PDF, every slide inspected, one crowded card fixed on slide 3 |
| Speaker notes | Present on all 5 slides (141-247 words each, with sources) |
| `validate.py` (DOCX and PPTX) | PASS |
| Privacy scan of package XML | No e-mail addresses, no embedded media |
| `python scripts/validate_baseline.py` | PASS |

SHA-256:

- Summary DOCX: `1955c93387e3d91bb19d6bb5c42b41996814711220352e213e47ebf4f41e0e6e`
- Slides PPTX: `3b342057ac041a6ccd3a62a00e82cf163dcf945ff4b011907d035d573b2733cc`

## Pending

- Owner read-through and rehearsal; optional peer source check by M3 (A-055a)
- Required CI checks and merge by an authorized human
- Consolidation into the four-page summary and chapter deck, once CG-41 is delivered
- CG-21 stays open until consolidation is accepted

## AI-use disclosure

Claude Code assisted with reading the rendered pages, drafting and editing the wording, building the files and checking them. The author is responsible for the content.
