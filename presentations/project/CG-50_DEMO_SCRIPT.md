# CG-50 release-candidate demo script

Status: recorded 20 Dec 2026 as `CG-50_CodeGuard_Demo.mp4` (5:43) from `main` @ `bc78e8d`, after live Jira showed CG-42 and CG-49 Done. The spoken narration is in `recording/narration/`; it follows this script, with wording adjusted to the values on screen. Actual segment times are in `CG-50_RELEASE_EVIDENCE.md`.

Target duration: 7–9 minutes (the recording runs 5:43). Use a 1920×1080 capture at a readable browser zoom. Record the running release candidate, not fixtures or mock UI. Use only synthetic repository samples.

## 1. Reproducible setup

Record the exact release commit or tag in the final evidence file. For this draft, the presentation branch starts from merged `main` commit `68eea06554a0a5528462eac876af0370f7c55a47`; the CG-42 system run identifies tested candidate `a04933b6aa96`.

Prerequisites:

- JDK 21 with `JAVA_HOME` pointing to the same JDK.
- Node.js 22.22.0 or newer.
- Backend artifact built with the Maven wrapper.
- Frontend dependencies installed from `package-lock.json`.

From a clean checkout:

```powershell
cd backend
.\mvnw.cmd -B -ntp clean verify
cd ..\frontend
npm ci
npm run lint
npm test
npm run build
```

Start the API and UI in separate terminals from the repository root:

```powershell
java -jar backend/api/target/api-0.1.0-SNAPSHOT.jar
```

```powershell
cd frontend
npm run dev
```

Open `http://localhost:5173/`. Before recording, confirm `GET http://127.0.0.1:8080/api/v1/rules` returns 21 entries. Put `samples/valid/CorrectedVariables.java` and `samples/syntax/MissingSemicolon.java` in an easy-to-find folder for the upload steps. Clear unrelated notifications and do not show private browser tabs or terminal history.

## 2. Shot list and narration

### 0:00–0:35 — Scope and safety

Visual: Editor route with no result.

Narration:

> CodeGuard is a local Java 21 static-analysis application. It accepts one Java file, reports supported findings in four categories, and never executes submitted code. The browser, API and worker run on this computer. The application has no account, database, cloud service or runtime AI.

Verification: address bar shows `localhost:5173`; no result is visible before analysis.

### 0:35–1:25 — Upload, edit and input validation

Visual steps:

1. Choose **Upload .java** and select `samples/valid/CorrectedVariables.java`.
2. Point out the file name, editor contents, line counter and UTF-8 size counter.
3. Add and remove a harmless space or comment to show editing.
4. Change the name temporarily to `bad.txt` and show that validation disables **Analyze**.
5. Restore a valid `.java` name.

Narration:

> Users can upload, paste or edit Java source in Monaco. The client checks a plain Java file name, nonblank source, the 128 KiB limit and the 5,000-line limit. The API and worker validate the same boundaries again. A validation error prevents analysis rather than sending an ambiguous request.

Verification: do not analyze `bad.txt`; show the visible validation message.

### 1:25–2:30 — Built-in sample and three rule categories

Visual steps:

1. Choose **Load sample**.
2. Choose **Analyze**.
3. Wait for the real response.
4. Point out `COMPLETE`, the finding count and `21 / 21` executed rules.
5. Scroll through findings showing variable, logic and quality entries.

Narration:

> The built-in sample is synthetic and deliberately contains supported defects. In the verified CG-49 walkthrough, this source returned nine findings: two variable, two logic and five quality findings, with every catalog rule executed. Complete describes rule execution. It does not mean the source is defect-free or prove program correctness.

Verification: if the current run differs, narrate the values shown and update the final evidence. Never force the screen to match the earlier nine-finding run.

### 2:30–3:25 — Findings, filtering and source navigation

Visual steps:

1. Open **Dashboard**.
2. Filter to `HIGH` severity, then clear it.
3. Filter by `LOGIC`, then by `QUALITY`.
4. Select `LOG-07` if it appears in the current sample.
5. Show rule ID, severity, confidence, location, description and suggested fix.
6. Choose **Show in editor** and show the highlighted range.

Narration:

> The dashboard derives its counts from the current immutable result. Filters narrow the same finding set by severity, category, confidence, rule or text. Severity describes impact, while definite or potential confidence describes evidence strength. A source location can be absent; CodeGuard does not fabricate one.

Verification: the selected finding and editor marker refer to the same rule and line.

### 3:25–4:05 — API-backed rules catalog

Visual steps:

1. Open **Rules**.
2. Show the four category groups and the 21 rows.
3. Point out the maintainability thresholds.

Narration:

> The rules page reads the API catalog. Version one contains three syntax rules, five variable rules, seven logic rules and six quality rules. The frozen quality boundaries are 30 duplicate tokens, nesting deeper than three, methods longer than 50 countable lines and more than five parameters. The catalog describes available rules. Each result separately records whether every rule executed, skipped or failed.

Verification: count 21 visible catalog entries or show the route's reported total.

### 4:05–5:00 — Partial result and the syntax category

Visual steps:

1. Return to **Editor**.
2. Upload `samples/syntax/MissingSemicolon.java`.
3. Analyze it.
4. Show `PARTIAL`, the `SYN-01` finding, limitations and skipped rule reasons.

Narration:

> A syntax error is a valid analysis request and returns HTTP 200 with a syntax finding. This result is partial because the compiler could not provide every semantic fact and AST-based checks could not all run. The UI exposes those limitations and the skipped rule statuses. It does not treat an incomplete analysis as a clean result.

Verification: show `SYN-01`, `PARTIAL`, and the limitation or skipped-rule text together.

### 5:00–5:45 — Stale-result prevention

Visual steps:

1. With the partial result visible, change the file name or source.
2. Show that the previous result disappears immediately.
3. Open **Reports** and show the no-current-result state and disabled exports.

Narration:

> The frontend binds a result to the exact file name and source snapshot that produced it. Any edit clears the result. If an older request finishes later, the browser discards it. Reports and exports stay disabled until a new analysis completes, so a stale report cannot appear current.

Verification: no previous counts, findings or enabled export controls remain after the edit.

### 5:45–6:50 — Current HTML and JSON exports

Visual steps:

1. Restore the built-in sample and analyze it again.
2. Open **Reports**.
3. Review metadata, status, findings, limitations and all rule statuses.
4. Choose **Download HTML** and **Download JSON**.
5. Open both downloaded files.
6. In HTML, show the standalone readable report.
7. In JSON, show the v1 result status, findings and rule statuses.

Narration:

> Reports come from the current browser snapshot. The HTML file escapes untrusted text and contains no active script. The JSON file preserves the version-one analysis result for tooling and evidence. Editing the source would disable both downloads again.

Verification: record the two downloaded filenames, sizes and hashes in `CG-50_RELEASE_EVIDENCE.md`. Confirm both open without network access.

### 6:50–7:40 — Evidence and limitations

Visual: final presentation testing slide or repository test report, with private information excluded.

Narration:

> CG-42 executed 64 planned system cases on the packaged candidate and recorded 64 passes, no failures and no cases left unrun. The same report records 79 passed RTM rows and a 1,000-line median of 525 milliseconds on its declared Apple M3 environment, against the five-second target. Those figures apply to that run and platform. CodeGuard remains a bounded single-file analyzer. It resolves only the file and JDK, and worker process separation is not an operating-system sandbox.

Verification: figures match `docs/testing/TEST_EXECUTION_REPORT.md`; do not replace them with local draft-build counts.

### 7:40–8:00 — Close

Visual: presentation close slide.

Narration:

> The release package combines the source, design and user documentation, traceability, test report, project presentation and this verified walkthrough. Final acceptance still requires the MP4 playback, audible narration, readable UI, opened exports, green pull-request checks and reviewer handoff.

## 3. Recording acceptance checklist

- [x] Live Jira confirms CG-42 and CG-49 Done; both are merged into `main`.
- [x] Recording identifies the exact release commit or tag.
- [x] UI text is readable at normal playback size.
- [x] Upload, editing and invalid-name validation are visible.
- [x] Syntax, variable, logic and quality findings are demonstrated with real responses.
- [x] Dashboard filtering, finding details and source navigation are visible.
- [x] API-backed 21-rule catalog is visible.
- [x] A real `PARTIAL` result shows limitations and skipped rules.
- [x] Editing clears the result and disables export.
- [x] Current HTML and JSON files download, open and match the shown analysis.
- [x] Full MP4 plays from start to finish with audible, intelligible narration.
- [x] No mocks, private tabs, credentials, personal data or university-owned source material appear.
- [x] Final figures and claims match the merged evidence.
