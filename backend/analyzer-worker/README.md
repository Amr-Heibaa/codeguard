# analyzer-worker — isolated JVM worker (CG-15 prototype)

One short-lived JVM per analysis (D-039), speaking the v1 worker IPC in [API_CONTRACT.md](../../docs/architecture/API_CONTRACT.md#worker-ipc-api--analyzer-worker).

| Class | Role |
|---|---|
| `WorkerMain` | Worker entry point. Reads one `WorkerRequest` from stdin (capped), re-validates it with `RequestValidator`, runs `AnalysisEngine` (CG-18), writes one `WorkerResponse` to stdout, exits 0. Exit 2 = rejected request, 1 = internal error. |
| `WorkerLauncher` | Supervisor used by the API (CG-17). `run(WorkerRequest)` returns an `Outcome` (`OK`, `TIMEOUT`, `EXIT_NONZERO`, `MALFORMED_OUTPUT`, `OUTPUT_TOO_LARGE`, `LAUNCH_FAILED`) and never throws for worker failures. |

**Transport vs analysis status:** `Outcome.kind == OK` only means a valid v1 `WorkerResponse` arrived. The analysis inside it has its own `status` (`COMPLETE`/`PARTIAL`/`FAILED`); an `OK` outcome with `FAILED` analysis is still HTTP 200 (API_CONTRACT.md). Only non-`OK` kinds become 500/504.

**Scope:** the worker runs javac, the shared AST and every registered rule through [AnalysisEngine](../../docs/architecture/ANALYSIS_ENGINE.md). Rules not implemented yet are `SKIPPED`, so `status` is `PARTIAL` for now.

## What the launcher enforces

- Fixed command, no shell: `<java.home>/bin/java` + fixed JVM flags + `-cp <server classpath> <main class>`. No request data is ever an argument; source travels only over stdin.
- JVM flags: `-Xms32m -Xmx256m -Xss2m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError -XX:-UsePerfData -Dfile.encoding=UTF-8 -Djava.awt.headless=true`, plus `-Djava.io.tmpdir=<private dir>`. Out of memory exits non-zero → `EXIT_NONZERO`.
- Environment cleared (only `SystemRoot` kept on Windows), so `JAVA_TOOL_OPTIONS`, `CLASSPATH` and secrets are not inherited.
- Working directory: a fresh empty temp dir, deleted on every path. The worker writes no files; source is never persisted.
- Pipes serviced on virtual threads: stdin write, stdout capped at 4 MiB (worker killed when exceeded), stderr capped at 64 KiB and returned in the `Outcome` only (operational text, never source; do not persist).
- Hard deadline 10 s (`DEADLINE`), measured from `run()` entry, so it covers temp-dir creation, process creation, JVM startup, IPC and analysis. On expiry the process and any descendants are `destroyForcibly`-ed, then reaped; a blocked stdin write or stdout read ends when the pipe closes.
- Exceptions inside the launcher, cleanup included, become `LAUNCH_FAILED` with the worker's real state in `survivor`; `run()` throws only JVM `Error`s, and callers must then assume a worker may be alive.
- Response checks: valid JSON `WorkerResponse`, `protocolVersion` 1, `analysisId` equal to the request's; otherwise `MALFORMED_OUTPUT`.
- No user code execution (D-018): nothing is compiled to bytecode, loaded or run. A test submits `static { System.exit(42); }` and gets a normal result.

## Handoff to CG-17

Implemented in [api](../api/README.md); the rules below still bind any change there.

- Call `WorkerLauncher.forWorkerMain(classPath).run(request)` after `RequestValidator` passes, holding the one-analysis permit (D-046) for the whole call. The launcher itself does not limit concurrency.
- **Mandatory fail-closed rule:** release the one-analysis permit only when `outcome.workerTerminated()` is true. If it is false, `outcome.survivor()` is the still-running worker `ProcessHandle`: keep the permit held, answer new analyses with 429 `ANALYZER_BUSY` (existing v1 code, no contract change), call `survivor.destroyForcibly()` again and release the permit only from `survivor.onExit()` (or once `survivor.isAlive()` is false). Never start a second worker while a previous one may be alive. Log the kind and that termination was unconfirmed; never the source or stderr.
- Map `Outcome`: `OK` → 200 with `result`; `TIMEOUT` → 504 `ANALYSIS_TIMEOUT`; every other kind → 500 `INTERNAL_ERROR`. Do not return or persist `stderr`/`detail` (log at most the kind and exit code).
- **Packaging:** the worker needs a plain class path. Spring Boot's executable fat jar keeps dependencies as nested jars (`BOOT-INF/lib/*.jar`), which `java -cp` cannot read, so `System.getProperty("java.class.path")` of the packaged API is **not** usable. CG-17 must ship analyzer-worker, analyzer-core, JavaParser and Jackson as plain jars (e.g. `maven-dependency-plugin:copy-dependencies` into a `worker/lib` directory next to the API jar, passed as `worker/lib/*`), or run the API from an exploded layout. In tests and `mvn spring-boot:run`, `java.class.path` works as is.
- Java executable is `java.home` of the API's JVM, so the worker runs on the same JDK 21.

## Deadline: what "10 s" means

Three phases, all measured from `run()` entry by `stallIsKilledAtTenSecondDeadline` (a stub that ignores stdin and spins the CPU, with a blocked 120 KiB stdin write). The `TIMEOUT` outcome's `detail` carries the first two numbers.

1. **Detection:** `Process.waitFor` returns false once the remaining time hits 0. The worker has been running the whole time; no result is accepted after this point. A result counts only if the process exited *before* detection.
2. **Termination:** `destroyForcibly` on the worker and any descendants (SIGKILL on Linux, `TerminateProcess` on Windows), then reaped (`waitFor`, up to 5 s). Analysis CPU stops here; the gap after detection is OS kill latency.
3. **Return/cleanup:** collect capped stderr, close pipe threads, delete the temp dir; then `run()` returns `TIMEOUT` (504 in CG-17).

| Environment | Detected | Terminated | `run()` returned |
|---|---|---|---|
| Windows 11 local, run 1 | 10,013 ms | 10,036 ms | 10,069 ms |
| Windows 11 local, run 2 (full `verify`) | 10,000 ms | 10,022 ms | 10,051 ms |
| Linux CI (ubuntu-26.04), run 49406503651 | 10,000 ms | 10,007 ms | 10,019 ms |

Limits: the worker may use CPU for the OS kill latency past 10 s (tens of ms measured), and the response is sent after that, so "10 s" is the kill point, not the worst-case response time. If the OS fails to kill the process within 5 s, `run()` still returns (it does not wait on the survivor's pipes) with `Outcome.workerTerminated() == false` and `survivor()` set, so the caller can fail closed (see the CG-17 handoff); `detail` also says `STILL ALIVE`. The result is discarded either way. Never observed, and not covered by a test because no portable process resists `destroyForcibly`. `survivor` tracks the worker JVM only: the worker never starts child processes, and orphans of an already exited process cannot be enumerated. The test bound is 10–11 s and asserts no child process is alive when `run()` returns.

## Isolation limits (be honest)

Process separation is **not a security sandbox** (SECURITY.md, D-039). The worker runs as the same OS user as the API with the same file-system and network permissions. There is no seccomp, container, job object, cgroup, chroot or Java SecurityManager (deprecated for removal, JEP 411). Protection relies on the worker never executing submitted code; the limits above bound resource use and blast radius, not a malicious worker binary. CPU is bounded only by the 10 s wall-clock deadline.

**Memory:** `-Xmx256m` caps the Java heap only. It is **not** a limit on total process memory: metaspace, code cache, thread stacks (`-Xss2m` per thread), GC structures and direct buffers come on top, and no OS limit (cgroup, job object, `ulimit`) is applied. A heap exhaustion ends the worker (`ExitOnOutOfMemoryError` → `EXIT_NONZERO`); native growth is bounded only by the deadline.

## Tests and evidence

`WorkerLauncherTest` starts a real JVM in every test: normal result, syntax error (compiler findings, AST limitation), 20,000 nested parentheses (no crash), submitted code not executed, request over limits, deliberate stall killed at 10 s while the launcher's 120 KiB stdin write is blocked (more than an OS pipe buffer), crash then a normal run with the same launcher, malformed output, wrong protocol version, and a flood (5 MiB stderr, then endless stdout) killed by the 4 MiB cap well before the deadline with stderr kept at 64 KiB. After each test it asserts no child process is alive and the temp base is empty. Stub workers live in test sources only.

Benchmark (`benchmarkStartupAndAnalysis`, 5 launches each, wall clock = launch to parsed result; "analysis" = `durationMs` inside the worker; input `src/test/resources/Benchmark.java`, synthetic, 4,903 lines / 86 KiB):

| Environment | Small (5 lines) wall median | analysis | Large (4,903 lines) wall median | analysis |
|---|---|---|---|---|
| Windows 11, Temurin 21.0.13, local | 634 ms (623–642) | 188 ms | 1,000 ms (966–1,007) | 513 ms |
| Linux, GitHub Actions `ubuntu-latest` (image ubuntu-26.04), CI run 49404495482 | 587 ms (583–600) | 176 ms | 1,005 ms (991–1,030) | 581 ms |
| Same, CI run 49405225260 (after deadline/flood test changes) | 391 ms (372–400) | 119 ms | 641 ms (636–649) | 365 ms |
| Windows 11, Temurin 21.0.13, local, with the CG-18 engine | 1,163 ms (1,144–1,172) | 610 ms | 1,840 ms (1,780–1,882) | 1,221 ms |

Hosted runners vary run to run (~35% here). Startup overhead (roughly 250–450 ms per JVM) is well inside the 10 s budget; JIT warm-up dominates the analysis time of a fresh JVM. The first three rows measured parsing only (CG-15); the CG-18 row adds javac and the seven rules merged so far, about twice the analysis time.

Run: `./mvnw -B -pl analyzer-worker -am verify` (JDK 21).
