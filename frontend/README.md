# Frontend — CodeGuard UI shell (CG-27)

React 19 + TypeScript + Vite, Tailwind CSS v4 + shadcn/ui conventions, React Router. Exact-pinned dependencies, `package-lock.json`. Node ≥ 22.22 (required by react-router 8).

Commands: `npm ci`, `npm run lint`, `npm test`, `npm run build`, `npm run dev`.

## Layout

| Path | What |
|---|---|
| `src/routes.tsx` | The four D-043 pages under one `AppLayout`; unknown paths redirect to `/` |
| `src/pages/` | `EditorPage` (`/`, CG-28: file name, upload, sample, clear, Monaco, live size/line counter), `DashboardPage` (`/dashboard`), `RulesPage` (`/rules`), `ReportsPage` (`/reports`) |
| `src/components/CodeEditor.tsx` | Monaco editor, bundled locally from `monaco-editor` (editor core + Java tokenizer + editor worker; no CDN loader). Replaced by a textarea stub in tests (`src/test/setup.ts`) |
| `src/lib/source-input.ts` | Client-side input checks mirroring `RequestValidator`: file-name pattern, non-empty, 128 KiB UTF-8, 5,000 lines (same line counting), and `readJavaFile` (.java only, size checked before reading, strict UTF-8, BOM dropped, read failures reported) |
| `src/services/api.ts` | Typed clients for `POST /api/v1/analyses` and `GET /api/v1/rules` at `http://127.0.0.1:8080/api/v1`; contract, HTTP, network and abort failures become readable typed outcomes |
| `src/lib/markers.ts` | Defects → editor markers (CRITICAL/HIGH error, MEDIUM warning, LOW info); zero-width javac positions widened one column; defects without a location are not placed |
| `src/lib/report.ts` | Shared preview model plus CG-48 JSON/standalone HTML serialization, safe filenames and Blob download cleanup |
| `src/services/sample.ts` | Synthetic sample file (FR-007) |
| `src/components/` | `AppLayout` (responsive header nav + footer), `PageHeader`, `SeverityBadge`/`StatusBadge`/`RuleStatusBadge` (the only place severity/status colours live) |
| `src/components/ui/` | shadcn/ui-style `Button`, `Card`, `Badge`; `components.json` lets `npx shadcn add <x>` drop more in |
| `src/hooks/` | `AnalysisProvider` + `useAnalysis()`: `fileName`, `sourceCode`, `result`, `pending`, `error`, `analyze()`. `analyze()` sends a frozen snapshot; editing during a request aborts it and says so; a superseded or out-of-order response is dropped. Changing the file name or source clears `result`, so a stale result is never shown as current. `result` is frozen. |
| `src/services/mocks.ts` | Typed mocks = the frozen v1 fixtures in `docs/architecture/fixtures` (`mockResults.complete/partial/failed`, `mockRuleCatalog`, `mockError`) |
| `src/types/contract.ts` | Contract v1 types (CG-14, frozen) |

`@/` resolves to `src/`. No remote fonts, CDN or services at runtime: system font stack, assets in `public/`.

## Dependency decisions (D-044 unchanged)

| Library | Decision | Why |
|---|---|---|
| react-router 8.5.4 | Added | D-043 |
| tailwindcss + @tailwindcss/vite 4.3.5, clsx, tailwind-merge | Added | D-005; `cn()` is the shadcn helper. `class-variance-authority`/Radix skipped until a component needs them |
| Zustand | Rejected | D-044 is hooks + context; one small shared state |
| TanStack Query | Not now | Two endpoints, one request at a time; a `fetch` in a hook is enough. Revisit only with a D-044 amendment |
| React Hook Form + Zod | Not now | The only form is file name + source; validation rules already exist in `RequestValidator` and contract constants (`MAX_SOURCE_BYTES`, `MAX_SOURCE_LINES`) |
| monaco-editor 0.58.0, @monaco-editor/react 4.7.0 | Added (CG-28) | D-005 Monaco; `loader.config({ monaco })` uses the local package, so nothing is fetched at runtime |
| Orval | Rejected | No OpenAPI spec; contract types are hand-written with fixture parity tests (CG-14) |

## Handoff to dependent tasks

- **CG-28 Editor (done):** input goes through `setFileName`/`setSourceCode`, so editing invalidates the result.
- **CG-29 API wiring (done):** Analyze is enabled only when the input is valid; the result panel shows status, limitations (when not COMPLETE) and findings; clicking a finding's position reveals it in Monaco. Run it: start the API (`backend/api/README.md`), then `npm run dev` on port 5173 (CORS allows only 5173).
- **CG-37 Dashboard (done):** `/dashboard` shows the counts of `result.summary` (never recomputed) as a severity bar chart and category tiles, and filters `result.defects` by severity, category, confidence (any of each), rule and text, combined with AND. Filter logic is pure in `src/lib/filters.ts`; chips are `aria-pressed` buttons, so they work from the keyboard. Each new analysis starts with no filters. Zero findings use the report's per-status wording, so they are distinguishable from "No findings match the filters"; no result, a running analysis and an edited (stale) snapshot each say so. `ConfidenceBadge` draws POTENTIAL dashed and worded "Potential". Tests: `src/lib/filters.test.ts`, `src/pages/DashboardPage.test.tsx` (synthetic mixed result in `src/test/results.ts`, v1 fixtures, real engine output).
- **CG-38 Details and status (done):** the dashboard's `AnalysisStatusPanel` explains COMPLETE/PARTIAL/FAILED, lists every limitation (keyed by position, since codes can repeat) and every rule that was SKIPPED or FAILED with its reason, shown alongside findings. Selecting a finding opens `DefectDetails`: title, severity, confidence (POTENTIAL with an explicit "may not be a defect" note), rule, category, description, location ("Location unknown" when null), rule-based fix ("No suggested fix" when null). "Show in editor" navigates to `/` with the location in router state; `EditorPage` passes it to `CodeEditor`'s `reveal` prop only while a result is current, so an edited (stale) snapshot never jumps. A filtered-out finding is deselected. Tests: `src/components/AnalysisStatusPanel.test.tsx`, `src/components/DefectDetails.test.tsx`, `src/pages/DefectNavigation.test.tsx`.
- **CG-46 Rules (done):** `RulesPage` loads `GET /api/v1/rules`, validates the response, filters all four categories and renders scope, defaults, thresholds and limitations. The page explicitly states that the full frozen catalog is not an implementation/execution claim.
- **CG-47 Reports (done):** see below.
- **CG-48 Export (done):** `ReportsPage` downloads only the current non-pending result. JSON is the unchanged `AnalysisResult`; HTML renders `buildReport(result)`, limitations and rule statuses with every string escaped.

## Reports (CG-47)

`/reports` previews `useAnalysis().result`, the snapshot for the current file name and code. Editing either one clears it, so the page falls back to "No current result"; it also shows a running analysis and the last error. Counts come from `result.summary`, not recomputed. Limitations appear for every status. `location: null` reads "Location unknown", a null fix "No suggested fix", and times are UTC as sent by the API. Zero findings are worded per status, so a PARTIAL or FAILED result never reads as clean code.

Tests: `src/routes.test.tsx` (each route renders in the layout, active link, navigation, redirect, mock result flow), `src/lib/report.test.ts` and `src/pages/ReportsPage.test.tsx` (report against the v1 fixtures and real engine output), `src/hooks/AnalysisProvider.test.tsx` (stale-result invalidation), `src/types/contract.test.ts` (fixture parity).

## Report exports (CG-48)

The HTML and JSON buttons are disabled without a current result and while an analysis is pending. Editing code or the file name clears the result through `AnalysisProvider`, so stale or historical data cannot be exported. JSON uses `JSON.stringify(result)` without a wrapper. HTML is a standalone offline document containing the same metadata, status note, summary, findings, limitations and rule statuses as the preview. It has no scripts, raw source, network references or external assets; all contract text is HTML-escaped and a restrictive content-security policy is embedded. Downloads use sanitized bounded filenames, a Blob URL, and immediate `URL.revokeObjectURL` cleanup. Synthetic examples are in `samples/reports/`.
