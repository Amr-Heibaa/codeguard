# CodeGuard user guide

CodeGuard is a local web application that analyzes one Java source file without executing it. It reports the supported syntax, variable, logic and maintainability findings, along with severity, confidence, source location and a rule-based suggestion. A clean result is not proof that a program is correct.

This guide describes the integrated application on `main` after CG-19, CG-38, CG-46 and CG-48. For design rationale and boundaries, see the [architecture](../architecture/ARCHITECTURE.md); for editor-specific details, see the [variable analysis and editor guide](../guides/VARIABLE_ANALYSIS_AND_EDITOR.md).

## 1. Install and verify prerequisites

Install:

- Git.
- JDK 21. `JAVA_HOME` must point to that JDK; having a different `java` first on `PATH` is not enough.
- Node.js 22.22.0 or newer. The repository's `.nvmrc` selects the CI major version.
- No separate Maven installation. Use the checked-in Maven Wrapper 3.10.3.

Verify both the executable and `JAVA_HOME` before building:

```bash
java -version
node --version
```

Windows PowerShell:

```powershell
$env:JAVA_HOME
& "$env:JAVA_HOME\bin\java.exe" -version
```

Linux/macOS:

```bash
printf '%s\n' "$JAVA_HOME"
"$JAVA_HOME/bin/java" -version
```

Clone and build from a clean checkout:

```bash
git clone https://github.com/Amr-Heibaa/codeguard.git
cd codeguard/backend
./mvnw -B -ntp clean verify
cd ../frontend
npm ci
npm run lint
npm test
npm run build
```

On Windows, use `mvnw.cmd -B -ntp clean verify`. The first build downloads the pinned application build dependencies. CodeGuard never downloads dependencies for submitted Java source.

## 2. Clean startup

The backend build creates both `backend/api/target/api-0.1.0-SNAPSHOT.jar` and `backend/api/target/worker/lib/`. Keep the `worker/lib` directory next to the API jar.

Start two terminals from the repository root.

Terminal 1 — API:

```bash
java -jar backend/api/target/api-0.1.0-SNAPSHOT.jar
```

Terminal 2 — UI:

```bash
cd frontend
npm run dev
```

Open <http://localhost:5173/>. The API listens only on IPv4 loopback at `http://127.0.0.1:8080`. The supported UI origin is Vite on port 5173; `npm run preview` uses another port and is blocked by CORS.

Before using the UI, these checks should succeed:

```bash
curl http://127.0.0.1:8080/api/v1/rules
curl http://localhost:5173/
```

The rules response contains 21 entries. If API startup says port 8080 is in use, stop the earlier CodeGuard API instance or identify the conflicting process before retrying. Do not start on an arbitrary port: the frontend's v1 client intentionally calls port 8080.

## 3. Analyze a file

1. On **Editor**, enter a plain `.java` file name such as `Sample.java`.
2. Paste or type code, choose **Upload .java**, or choose **Load sample**. The built-in sample is synthetic and contains deliberate supported defects.
3. Check the live line and UTF-8 size counters. **Analyze** is enabled only while the client-side input checks pass.
4. Choose **Analyze**. The UI freezes the current file name and source as a request snapshot. A later edit clears the old result; if an edit happens while analysis is running, the response is discarded as stale.
5. Review the status and findings in the editor, then use **Open dashboard** for counts, filters and details.
6. Edit the code and analyze again. Results never update themselves and an old export is never presented as current.

The verified built-in sample returned `COMPLETE`, 9 findings and 21 of 21 executed rules on 19 Dec 2026. Counts depend on the submitted source and version; the screenshot is evidence of that run, not a fixed expected count for every future version.

![Editor with the synthetic sample and a complete nine-finding result](img/01-editor-complete.jpg)

### Input constraints

| Constraint | Accepted value |
|---|---|
| Scope | One Java source file per request |
| File name | Java identifier plus `.java`, at most 100 identifier characters; no path, slash or directory |
| Source | Present and not blank |
| Encoded size | At most 131,072 UTF-8 bytes (128 KiB) |
| Lines | At most 5,000; CRLF, CR and LF are recognized; one trailing terminator adds no line |
| Java scope | Java 21 source within the documented single-file, standard-JDK analysis scope |
| Dependencies | Submitted-code dependencies are never downloaded; symbols resolve only from the file and JDK |
| Concurrency | One analysis at a time; no queue |
| Deadline | Worker stopped after 10 seconds; a timeout returns no partial result |

The browser mirrors these checks for quick feedback, but the API and worker both validate again. Java that does not compile is still a valid request: supported compiler problems are findings in an HTTP 200 analysis result.

## 4. Read findings and status

An analysis has one of three statuses:

- `COMPLETE`: every catalog rule executed. It does not mean there are no findings and is not proof of correctness.
- `PARTIAL`: at least one rule executed and at least one was skipped or failed. Read every limitation and rule status.
- `FAILED`: no rule executed. The result explains the limitations; do not treat it as a clean analysis.

Each finding shows:

- stable rule ID and category (`SYNTAX`, `VARIABLE`, `LOGIC`, or `QUALITY`);
- severity (`CRITICAL`, `HIGH`, `MEDIUM`, or `LOW`);
- confidence (`DEFINITE` or `POTENTIAL`), which is evidence strength, not severity;
- title and description;
- nullable source location, using 1-based UTF-16 columns and an exclusive end position;
- a rule-based suggested fix when a safe one exists.

Choose a location in the editor to reveal the range. On **Dashboard**, filter by severity, category, confidence, rule or text; select a row to see the full explanation and choose **Show in editor**. A missing location is displayed as such—CodeGuard never fabricates one.

![Selected dashboard details for the division-by-zero finding](img/02-dashboard-details.jpg)

## 5. Rules catalog

The **Rules** route reads `GET /api/v1/rules`; it is not a hard-coded statement that every rule ran in the current analysis. Always compare the catalog with that result's rule statuses and limitations.

| Category | Rule IDs | Supported intent |
|---|---|---|
| Syntax | `SYN-01`–`SYN-03` | Missing separators/braces, unclosed delimiters/literals, invalid declarations |
| Variable | `VAR-01`–`VAR-05` | Unused, undefined or uninitialized variables, incompatible types, unsafe conversions |
| Logic | `LOG-01`–`LOG-07` | Suspicious conditions, dead code, empty branches, infinite/suspicious loops, missing returns, division by zero |
| Quality | `QUAL-01`–`QUAL-06` | Duplicate code, missing documentation, naming, nesting, method length and parameter count |

The complete rule-by-rule scope, default severity/confidence, deterministic thresholds, boundary meanings and known false-negative/false-positive limits live in the canonical [rule catalog](../architecture/RULE_CATALOG.md). In particular, D-047 thresholds are 30 duplicate tokens, nesting deeper than 3, methods longer than 50 lines and more than 5 parameters.

![API-backed catalog showing the frozen v1 rules](img/03-rules-catalog.jpg)

## 6. Error and limitation states

### Input and transport errors

| What the UI shows | Cause | Action |
|---|---|---|
| File-name validation; Analyze disabled | Not a plain Java identifier ending in `.java` | Rename the label; do not include a path |
| Source size/line validation; Analyze disabled | Over 128 KiB or 5,000 lines | Reduce to one supported file |
| `INVALID_REQUEST` / HTTP 400 | Malformed/extra JSON, invalid name, blank source or invalid Unicode | Correct the request |
| `SOURCE_TOO_LARGE` / HTTP 413 | Decoded source or capped request body is too large | Reduce the input |
| `ANALYZER_BUSY` / HTTP 429 | The one worker permit is held | Wait, then retry; requests are not queued |
| `ANALYSIS_TIMEOUT` / HTTP 504 | Worker crossed the 10-second deadline and was stopped | Simplify/reduce the source and retry; no partial result exists |
| `INTERNAL_ERROR` / HTTP 500 | Worker crash, invalid worker response or launch/cleanup failure | Retry once; restart the API if it persists |
| Cannot reach API | API is stopped, crashed, or on the wrong address/port | Start/restart the packaged API at `127.0.0.1:8080` |
| Result discarded after edit | File name/source changed during analysis | Analyze the new snapshot |

![Actual invalid-file-name state; the stale result has been cleared and Analyze is disabled](img/05-invalid-file-name.jpg)

### Analysis limitations

Limitations are part of a 200 result, not transport errors. Syntax errors may stop semantic or data-flow checks; an AST parse failure skips AST-based rules; unresolved external libraries restrict symbol-based checks; a rule exception marks that rule failed while independent rules continue. Unknown compiler diagnostics become an explicit limitation rather than a guessed finding.

Important system limits:

- CodeGuard is static analysis, not exhaustive semantic verification.
- The worker is process-separated but not an OS security sandbox; it runs as the same user. The 256 MiB heap cap is not a total process-memory cap.
- Submitted code is parsed/analyzed with annotation processing off; bytecode is never generated, loaded or executed.
- Only one file and standard-JDK resolution are supported. Projects, build files and third-party dependency graphs are out of scope.
- Source is held in memory and not intentionally logged, stored or sent to an external service. The app has no database, login, cloud deployment or runtime AI.
- If the API is forcibly killed during analysis, its child worker is no longer supervised. See the [architecture limitations](../architecture/ARCHITECTURE.md#known-limitations) for recovery details.

## 7. Preview and export reports

Open **Reports** after a current result exists. The preview includes metadata, status note, limitations, severity/category summaries, findings, suggested fixes and all rule execution statuses.

- **Download HTML** creates an escaped standalone report for human viewing. Untrusted file names, findings and messages are HTML-escaped; the report contains no executable script.
- **Download JSON** creates the frozen v1 `AnalysisResult` as formatted JSON for tooling and evidence.

Exports are generated in the browser from the immutable current result. Changing the file name or source clears that result and disables both buttons until another analysis finishes. The browser chooses the download directory. The safe filename is derived from the Java basename and ends in `-codeguard-report.html` or `-codeguard-report.json`.

![Report preview and enabled HTML/JSON export controls for the synthetic sample](img/04-reports-export.jpg)

For exact export escaping and integration evidence, see [CG-52 evidence](../testing/CG-52_EVIDENCE.md) and its synthetic [HTML/JSON artifacts](../../samples/reports/).

## 8. Troubleshooting startup

| Symptom | Check |
|---|---|
| Maven rejects Java 17 although `java -version` says 21 | `JAVA_HOME` still points to 17; set it to the JDK 21 directory for the build and run |
| `worker/lib` missing | Run the backend `package`/`verify` build and keep `api/target/worker/lib` beside the jar |
| Port 8080 already in use | Identify the existing listener; stop an earlier CodeGuard API before retrying |
| Vite chooses another port | Free port 5173 and restart; the API CORS policy accepts only the documented origins |
| Rules page or analysis reports a network error | Confirm both processes are alive and use `http://localhost:5173` for the UI |
| npm engine warning | Upgrade to Node 22.22.0 or newer before treating local results as release evidence |

## 9. Further documentation

- [Detailed design documentation](../design/DESIGN_DOCUMENTATION.md)
- [System architecture and trust boundaries](../architecture/ARCHITECTURE.md)
- [Frozen REST/worker contract](../architecture/API_CONTRACT.md)
- [Analysis engine](../architecture/ANALYSIS_ENGINE.md) and [compiler analyzer](../architecture/COMPILER_ANALYZER.md)
- [Variable analysis and editor guide](../guides/VARIABLE_ANALYSIS_AND_EDITOR.md)
- [Requirements traceability matrix](../testing/RTM.csv), [test plan](../testing/TEST_PLAN.md), [CG-30 evidence](../testing/CG-30_EVIDENCE.md) and [CG-52 evidence](../testing/CG-52_EVIDENCE.md)
