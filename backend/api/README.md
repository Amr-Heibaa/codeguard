# api — REST API and worker management (CG-17)

Serves the two frozen v1 endpoints of [API_CONTRACT.md](../../docs/architecture/API_CONTRACT.md) and runs each analysis in its own JVM through [`WorkerLauncher`](../analyzer-worker/README.md).

| Class | Role |
|---|---|
| `AnalysisController` | `POST /api/v1/analyses`, `GET /api/v1/rules`; strict JSON, `RequestValidator`, worker outcome → HTTP |
| `WorkerManager` | One analysis at a time; releases the permit only when the worker process is known to be dead |
| `ApiExceptionHandler`, `ContainerErrorController` | Every other Spring or Tomcat error → `ErrorResponse`, class name logged, no exception text |
| `ApiConfig` | Loopback binding, CORS, worker class path |

## Run

```bash
cd backend && ./mvnw -B clean verify
java -jar api/target/api-0.1.0-SNAPSHOT.jar      # http://127.0.0.1:8080, JDK 21
```

**Packaging:** the API jar needs `worker/lib/` in the same folder (`api/target/worker/lib`, built by `package`): analyzer-worker, analyzer-core, JavaParser and Jackson as plain jars, no Spring. Copy both when moving the app; without it the API refuses to start. From classes (tests, IDE) the worker uses the API's own class path. Use `clean` after changing a dependency version, or the old jar stays in `worker/lib`.

## Behaviour

- **Local only:** binds to the loopback address in code; `server.address` cannot widen it. `--server.port` works.
- **CORS:** only `http://localhost:5173` and `http://127.0.0.1:5173` (Vite dev server), `GET`/`POST`, header `Content-Type`, no credentials. Other origins get 403 with Spring's plain-text body, which browsers do not expose to scripts.
- **Errors:** the contract table applies. Details it leaves open: a non-JSON content type is 400; an unpaired surrogate in `sourceCode` is 400; unknown path is 404, wrong method 405 and an `Accept` header without JSON 406, all with code `INVALID_REQUEST`. A truncated or undecodable body is 400.
- **Body cap:** 6 × 128 KiB + 4 KiB raw (worst-case JSON escaping) → 413 without parsing. For bodies of several MiB, Tomcat may close the connection before the client reads the 413.
- **Fail closed:** if a worker cannot be confirmed dead, new analyses get 429 until it exits. Launcher exceptions, including ones from its cleanup, become 500 and the next analysis runs. Only a JVM `Error` in the API (e.g. out of memory) leaves the worker state unknown: 429 until the API restarts.
- **Shutdown:** a normal stop uses Spring Boot's graceful shutdown (not tested here).
- **If the API process dies** (crash or force kill) during an analysis, the client gets a network error and the worker outlives the API. A normal analysis ends by itself within seconds (tested by `workerOfAKilledApiFinishesOnItsOwn`), but nothing enforces the 10 s deadline any more: a worker stuck on pathological input runs until someone ends that `java` process, bounded only by its 256 MiB heap cap. A restarted API does not know about it, so two workers can then run together. An empty `codeguard-worker-*` folder may remain in the temp directory; it never contains source.
- **Privacy:** source is held in memory only. Logs hold analysis ID, outcome kind and exit code; never source, worker stderr or parser messages.

## Handoff to CG-29 (editor ↔ API)

- **Base URL:** `http://127.0.0.1:8080/api/v1`. Prefer `127.0.0.1` over `localhost`: the API listens on IPv4 only. Keep Vite on port 5173 (`--strictPort`); another port is blocked by CORS.
- **Types:** `frontend/src/types/contract.ts` as is. No contract change was needed.
- **Call:** `POST /analyses` with `Content-Type: application/json` and exactly `{fileName, sourceCode}`; any extra field is 400.

| Response | Client behaviour |
|---|---|
| 200 | Check `status`: `PARTIAL` is normal today (rules not implemented yet are `SKIPPED`), `FAILED` has no usable findings; always show `limitations`. Syntax errors are findings here, not errors |
| 400 / 413 | Show `message`; the user must change the input |
| 429 | Another analysis is running; let the user retry. Nothing is queued |
| 500 / 504 | Show `message`, allow retry; no partial result exists |
| Network error / no JSON | API not running, or it died during the analysis. Tell the user to restart it, then resubmit; there is nothing to resume |
| 429 that never clears | A worker could not be stopped, or the API hit an internal `Error`; tell the user to restart the API |

- **Timing:** allow at least 15 s before a client-side abort: the worker is killed at 10 s and the 504 follows.
- **Abort does not cancel:** aborting `fetch` leaves the analysis running, so an immediate retry can get 429. Disable the button while pending, and drop stale results by comparing your request snapshot.
- **Markers:** positions are 1-based, UTF-16 columns, end exclusive, the same as Monaco ranges; `location: null` means no marker.
- **Try it:** start the API as above, then `curl -s http://127.0.0.1:8080/api/v1/analyses -H "Content-Type: application/json" -d '{"fileName":"A.java","sourceCode":"class A { int x = 1 }"}'` → 200 with a SYN-01 finding.

## Tests

| Suite | Covers |
|---|---|
| `AnalysisApiTest` (MockMvc, worker mocked) | Every status, v1 fixtures unchanged, limits at and over the boundary, malformed JSON, busy, recovery, surviving worker, CORS, no source in logs or errors |
| `RealWorkerRecoveryTest` (HTTP, real JVMs) | Stalled worker → 504 at 10 s with 429 meanwhile; crash and garbage output → 500; a normal analysis works after each |
| `PackagedApiIT` (`java -jar`, real worker from `worker/lib`) | Both endpoints, parallel requests, worker killed mid-analysis → 500 then 200, API killed mid-analysis, loopback only, no source in logs or on disk, refuses to start without `worker/lib` |
