# CG-41 / S1-CH12-029 handoff: Part C

## Task and repository state

- Issue: CG-41, Chapter 12 Contribution, Part C: Test Effort Estimation and Scheduling
- Owner: M3 (George). Reviewer: M1 (Amr) for consolidation (CG-21)
- Branch: `docs/cg-41-effort-estimation`, from `origin/main`
- Due: 16 December 2026 (Africa/Cairo); delivered late on 20 December. CG-41 gates CG-21 consolidation only.

## Scope

Part C per `docs/delivery/CHAPTER_12_PLAN.md`: Sections 12.8 to 12.9, printed pp. 377-391.

| Section | Pages | Covered |
| --- | --- | --- |
| 12.8 Test effort estimation | 377-378 | Effort as cost and time, productivity per person-day, three key factors and three others |
| 12.8.1 Number of test cases | 378-384 | Granularity (7-10 / 10-50 steps), estimation by test group with a 10-15% fudge factor, Table 12.6 (FR-ATM, 318 cases), function points (five function types, Table 12.7, 14 factors in Table 12.8, FP = UFP x (0.65 + 0.01 x PCA)), indirect method (Table 12.9, Hitachi 1 test per 10-15 LOC, 850-1,280) and direct method (FP^1.2, 251) with the book's reconciliation (170-256) |
| 12.8.2 Test case creation effort | 384-385 | Activities, Table 12.10, experience assumption, Capers Jones 30-300 per person-month |
| 12.8.3 Test case execution effort | 385-386 | Execution and failure-handling activities, rate falls with failure rate, Tables 12.11 and 12.12, case for automating regression |
| 12.9 Scheduling and test milestones | 387-391 | Task and milestone lists, dependencies and concurrency, resources, backward allocation, slack, contingency, review, ways to shorten execution, Gantt charts, Figure 12.2 FR-ATM schedule and its assumptions |

Part C starts at the 12.8 heading on p. 377, where Part B (CG-31) stops, and stops at the 12.10 System Test Automation heading on p. 391, where Part D (CG-51) begins.

## Files

- `CG-41_Effort_Estimation_Summary.docx`: one A4 page, built from the Part B document so styles match (Calibri 11 pt body, page ranges in the section headings, one rates table, numbered reference with the AI-use line)
- `CG-41_Effort_Estimation_Slides.pptx`: five editable 16:9 slides built from the Part B deck (same theme, title layout, footer and Reference line), with speaker notes (Notes, Suggested time and Sources with page numbers on every slide; AI-use line on slide 1); about 8 minutes
- `HANDOFF.md`

Slides: 1 title, 2 how many test cases (test groups and function points), 3 from function points to test cases (indirect vs direct), 4 creation and execution rates, 5 scheduling steps and a simplified Figure 12.2.

## Source verification

- Book PDF part 3 (pages 3-10) and part 4 (pages 1-7), printed pp. 377-391, were rendered and read as images.
- Every number in the summary, slides and notes was compared with those pages: 7-10 / 10-50 steps, 10-15% fudge factor, Table 12.6 totals (318 / 35 / 60; 150 = 60 + 90), Table 12.7 weights, 14 factors graded 0-5 and PCA 0-70, the FP formula and +/-35%, Table 12.9 (C 128, C++ 64, assembly 320), Hitachi 1 per 10-15 LOC and 850-1,280, FP^1.2 and 251, 170-256, Tables 10-12 rates, 4-6 years of experience, Capers Jones 30-300 per person-month, Gantt 1917, Figure 12.2 dates (3 Jan to 13 Apr; entry review 11 Feb; beta release 28 Mar), 168 test cases in 18 days, 15 days and 60 person-days for 318 tests.
- The Gantt drawing on slide 5 is an original simplification of Figure 12.2: bars use the figure's start and end dates; tasks are grouped. This is an AI-assisted check, not a human review.
- The repository contains no book pages, images or PDFs.

## Validation evidence

| Check | Result |
| --- | --- |
| DOCX | 1 page, 741 words; rendered to PDF with LibreOffice and inspected |
| PPTX | 5 slides; rendered to PDF with LibreOffice, every slide inspected; overlaps fixed on slides 1 and 5 |
| Speaker notes | Present on all 5 slides (87-245 words each, with sources) |
| Privacy scan of package XML | No e-mail addresses, no embedded media, no leftover CG-31 labels |

Not yet done: opening the files in Microsoft Word and PowerPoint (owner check before consolidation).

Markup repair (CG-21, 20 Dec): PowerPoint could not open the deck (doubled `<a:pPr>` in text paragraphs, an `adj` guide on the milestone diamonds). Both were removed; slide text and notes are identical, and the deck now opens and exports in PowerPoint. New slides SHA-256: `f14073c8a6eafe5fd84e8b053e309ae9fb1b49c0db24149a684c644f754968ce`.

SHA-256:

- Summary DOCX: `ff149a69ff8be24a8d44e0c779a0fcc7354caafa5518eaa284d637777666b401`
- Slides PPTX: `ae246046f0c081d35989d2f2de8ec8d5fedddbae52bd4444ade4dac038e58328`

## Pending

- Owner read-through and rehearsal; open both files in Word and PowerPoint
- M1 acceptance and consolidation into the four-page summary and the chapter deck (CG-21)

## AI-use disclosure

Claude Code assisted with reading the rendered pages, drafting and editing the wording, building the files and checking them. The author is responsible for the content.
