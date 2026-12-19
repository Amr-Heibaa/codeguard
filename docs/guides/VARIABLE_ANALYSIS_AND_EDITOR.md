# Variable analysis and editor (CG-32)

What CodeGuard checks about variables (VAR-01..05) and how the editor page takes input, validates it and shows results. Everything here describes `main` after CG-30 and was checked against the running application. Test evidence: [CG-30_EVIDENCE.md](../testing/CG-30_EVIDENCE.md). Rule details: [RULE_CATALOG.md](../architecture/RULE_CATALOG.md) and [COMPILER_ANALYZER.md](../architecture/COMPILER_ANALYZER.md).

## 1. Use cases

![Editor use cases](diagrams/editor-use-case.svg)

Source: [diagrams/editor-use-case.mmd](diagrams/editor-use-case.mmd) (Mermaid, editable).

| ID | Use case | Main flow | Alternatives |
|---|---|---|---|
| UC-1 | Enter code | Type or paste into the Monaco editor, click **Upload .java**, or **Load sample**. The file name field is filled from an upload or the sample | Upload refused: not `.java`, over 128 KiB (refused before reading), not valid UTF-8, read error |
| UC-2 | Validate input | Runs on every change: file name, empty code, 128 KiB, 5,000 lines. **Analyze** is enabled only when all pass | Message under the field; Analyze disabled |
| UC-3 | Analyze | **Analyze** sends the current file name and code once to `POST /api/v1/analyses`; the button shows "Analyzing…" | API error message, with **Try again** when retrying can help |
| UC-4 | Review findings | Status badge (COMPLETE / PARTIAL / FAILED), number of findings, the findings list, limitations when not COMPLETE, and **Open dashboard** | — |
| UC-5 | Jump to a finding | Click "Line X, col Y": the editor scrolls to and selects that place | A finding without a location shows "No position" |
| UC-6 | Edit and re-analyze | Any edit removes the shown result and markers; Analyze again for a new result | — |
| UC-7 | Clear | **Clear** empties the code (disabled when already empty) | — |

## 2. Editor flow

![Editor flow](diagrams/editor-flow.svg)

Source: [diagrams/editor-flow.mmd](diagrams/editor-flow.mmd). Implemented in `frontend/src/pages/EditorPage.tsx` and `frontend/src/hooks/AnalysisProvider.tsx`.

Uploaded `MixedFlow.java` after Analyze: markers in the editor, coloured by severity.

![Editor with markers](img/01-editor-markers.jpg)

The findings list under it; each location button moves the editor to the finding.

![Findings list](img/02-findings-list.jpg)

## 3. Supported variable cases

The table shows the real result for each sample in `samples/variables` (checked through the packaged API in `VariableWorkspaceIT`).

| Rule | Finds | Example (sample, line) | Severity / confidence | How |
|---|---|---|---|---|
| VAR-01 | A local variable that is declared but never read, including write-only ones (`w = 5;` but never read) and `for` / for-each variables | `int unused = 5;` (UnusedLocal.java, 3) | LOW / DEFINITE | AST and symbol resolver: matched by declaration, so scopes and shadowing are respected |
| VAR-02 | A variable name that does not exist | `return base + bonus;` (UndefinedVariable.java, 3) | CRITICAL / DEFINITE | javac `cant.resolve` for a *variable* |
| VAR-03 | A local read before it is assigned on every path | `return result;` (UninitializedVariable.java, 7) | CRITICAL / DEFINITE | javac definite assignment |
| VAR-04 | A value of the wrong type, including implicit lossy conversion | `int amount = "ten";` (IncompatibleType.java, 3) | CRITICAL / DEFINITE | javac `prob.found.req` |
| VAR-05 | An explicit cast that can lose data (`(int) aLong`, `(byte) 200`) or is unchecked (`(List<String>) anObject`) | `return (int) big;` (UnsafeConversion.java, 3) | MEDIUM / POTENTIAL | AST + resolved types, JLS widening table |

`samples/valid/CorrectedVariables.java` writes the same patterns correctly and gets no finding.

## 4. What is not reported, and why

| Case | Behavior | Reason |
|---|---|---|
| Unused fields and parameters | No VAR-01 | They can be used outside this file or be required by a signature |
| try-with-resources variables | No VAR-01 | `close()` reads them implicitly |
| A use that cannot be resolved | VAR-01 skipped for that name | Never guessed |
| Name from a missing import, e.g. `Missing.count()` with `import org.example.Missing;` | No VAR-02; limitation `UNRESOLVED_CONTEXT` | Only the file and the JDK are available, so the name may be real. A truly undefined name in the same file is still VAR-02 |
| VAR-03 when the file has VAR-02, VAR-04 or other attribution errors | VAR-03 is `SKIPPED`, result PARTIAL, limitation `FLOW_ANALYSIS_SKIPPED` | javac's flow pass does not run after those errors |
| VAR-02..04 when the file has syntax errors | `SKIPPED`, limitation `SEMANTIC_ANALYSIS_SKIPPED` | javac stops after the parse errors |
| Widening, identity and checked reference casts (`(long) anInt`, `(String) obj`); a constant that fits (`(byte) 10`) | No VAR-05 | Cannot lose data, or checked at run time |
| A cast whose source type is unknown | No VAR-05 | Skipped, never guessed |

Mixed file (from the tests): in a file that compiles, VAR-01, VAR-05 and VAR-03 are all reported. In a file with VAR-02 and VAR-04, VAR-01 is still reported but VAR-03 is skipped.

## 5. Input validation

The browser checks the input before sending; the API checks again and is the real boundary. Both use the same limits ([API_CONTRACT.md](../architecture/API_CONTRACT.md) "Request validation").

| Check | In the editor | From the API |
|---|---|---|
| File name: Java identifier + `.java`, no path (`My File.java`, `../A.java`, `A.txt` are refused) | "File name must be a plain Java identifier ending in .java, for example Main.java." Analyze disabled | 400 `INVALID_REQUEST` |
| Code is empty or only spaces | Analyze disabled | 400 `INVALID_REQUEST` |
| More than 131,072 UTF-8 bytes (a 2-byte character counts twice) | "The source is larger than 128 KiB (UTF-8)." | 413 `SOURCE_TOO_LARGE` |
| More than 5,000 lines (LF, CRLF and CR count the same; one final line break does not add a line) | "The source has more than 5,000 lines." | 413 `SOURCE_TOO_LARGE` |
| Uploaded file is not `.java`, too large or not UTF-8 | "Only .java files can be analyzed.", "The file is larger than 128 KiB.", "The file is not valid UTF-8 text." | — |

The counter under the editor shows lines and size against the limits, e.g. "12 / 5,000 lines · 0.2 / 128 KiB".

![Invalid file name](img/04-invalid-file-name.jpg)

Exactly 131,072 bytes and exactly 5,000 lines are accepted; one more is refused (CG-30, TC-044 and TC-045).

## 6. Stale results

A result always belongs to the exact code that was sent.

- Analyze freezes the file name and code it sends.
- Any edit removes the result and the markers. The editor shows "Input is valid." and the Dashboard and Reports pages show "No current result".
- An edit while an analysis is running cancels it and shows "The code changed during the analysis, so that result was discarded. Analyze again."
- A late answer from an older request is ignored.

After typing one comment line in the analyzed file, the result and markers are gone:

![Edit removes the result](img/03-edit-clears-result.jpg)

![Dashboard without a current result](img/05-dashboard-no-result.jpg)

## 7. API errors in the editor

| Response | Message | Try again |
|---|---|---|
| 400 `INVALID_REQUEST` | The analyzer rejected the request. Check the file name and code. | No |
| 413 `SOURCE_TOO_LARGE` | The code is over the 128 KiB or 5,000-line limit. | No |
| 429 `ANALYZER_BUSY` | Another analysis is running. Try again in a moment. | Yes |
| 500 `INTERNAL_ERROR` | The analyzer failed unexpectedly. Try again. | Yes |
| 504 `ANALYSIS_TIMEOUT` | The analysis took longer than 10 seconds and was stopped. No partial result is available. | Yes |
| API not running | Cannot reach the CodeGuard API at http://127.0.0.1:8080/api/v1. Start it, then try again. | Yes |

## 8. Limits of this document

- Screenshots: Chromium at 1280×900 on Windows 11, `main` after CG-30, synthetic code only.
- 429 and 504 were tested with unit tests only (CG-29), not forced against the real API.
- The full system run on the release candidate is CG-40.
