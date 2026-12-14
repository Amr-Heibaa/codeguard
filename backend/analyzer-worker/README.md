# analyzer-worker — isolated JVM worker (CG-15 prototype)

One short-lived JVM per analysis (D-039), speaking the v1 worker IPC in [API_CONTRACT.md](../../docs/architecture/API_CONTRACT.md#worker-ipc-api--analyzer-worker).

| Class | Role |
|---|---|
| `WorkerMain` | Worker entry point. Reads one `WorkerRequest` from stdin (capped), re-validates it with `RequestValidator`, parses with `AstParser` (JDK-only symbol resolution), writes one `WorkerResponse` to stdout, exits 0. Exit 2 = rejected request, 1 = internal error. |
| `WorkerLauncher` | Supervisor used by the API (CG-17). `run(WorkerRequest)` returns an `Outcome` (`OK`, `TIMEOUT`, `EXIT_NONZERO`, `MALFORMED_OUTPUT`, `OUTPUT_TOO_LARGE`, `LAUNCH_FAILED`) and never throws for worker failures. |

**Prototype scope:** the worker only parses. Rules are not run yet (CG-18), so every rule is `SKIPPED`, `status` is `FAILED` and a limitation says so.

## What the launcher enforces

- Fixed command, no shell: `<java.home>/bin/java` + fixed JVM flags + `-cp <server classpath> <main class>`. No request data is ever an argument; source travels only over stdin.
- JVM flags: `-Xms32m -Xmx256m -Xss2m -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError -XX:-UsePerfData -Dfile.encoding=UTF-8 -Djava.awt.headless=true`, plus `-Djava.io.tmpdir=<private dir>`. Out of memory exits non-zero → `EXIT_NONZERO`.
- Environment cleared (only `SystemRoot` kept on Windows), so `JAVA_TOOL_OPTIONS`, `CLASSPATH` and secrets are not inherited.
- Working directory: a fresh empty temp dir, deleted on every path. The worker writes no files; source is never persisted.
- Pipes serviced on virtual threads: stdin write, stdout capped at 4 MiB (worker killed when exceeded), stderr capped at 64 KiB and returned in the `Outcome` only (operational text, never source; do not persist).
- Hard deadline 10 s from start (`DEADLINE`): the process and any descendants are `destroyForcibly`-ed, then reaped.
- Response checks: valid JSON `WorkerResponse`, `protocolVersion` 1, `analysisId` equal to the request's; otherwise `MALFORMED_OUTPUT`.
- No user code execution (D-018): nothing is compiled to bytecode, loaded or run. A test submits `static { System.exit(42); }` and gets a normal result.

Not done here (CG-17): one-at-a-time concurrency, `Outcome` → HTTP mapping (`TIMEOUT` → 504 `ANALYSIS_TIMEOUT`, everything else non-OK → 500 `INTERNAL_ERROR`), and building the worker classpath from the packaged API. A Spring Boot fat jar's nested jars cannot be passed to `-cp`; CG-17 must ship the worker and its dependencies as plain jars (or an exploded directory).

## Isolation limits (be honest)

Process separation is **not a security sandbox** (SECURITY.md, D-039). The worker runs as the same OS user as the API with the same file-system and network permissions. There is no seccomp, container, job object, cgroup, chroot or Java SecurityManager (deprecated for removal, JEP 411). Protection relies on the worker never executing submitted code; the limits above bound resource use and blast radius, not a malicious worker binary. CPU is bounded only by the 10 s wall-clock deadline; total memory is bounded by `-Xmx` plus JVM native overhead, not by the OS.

## Tests and evidence

`WorkerLauncherTest` starts a real JVM in every test: normal result, syntax error (AST limitation), submitted code not executed, request over limits, deliberate stall killed at 10 s, crash then a normal run with the same launcher, malformed output, wrong protocol version, 5 MiB stdout flood. After each test it asserts no child process is alive and the temp base is empty. Stub workers live in test sources only.

Benchmark (`benchmarkStartupAndAnalysis`, 5 launches each, wall clock = launch to parsed result; "analysis" = `durationMs` inside the worker; input `src/test/resources/Benchmark.java`, synthetic, 4,903 lines / 86 KiB):

| Environment | Small (5 lines) wall median | analysis | Large (4,903 lines) wall median | analysis |
|---|---|---|---|---|
| Windows 11, Temurin 21.0.13, local | 634 ms (623–642) | 188 ms | 1,000 ms (966–1,007) | 513 ms |
| Linux, GitHub Actions `ubuntu-latest` | see PR CI log (`BENCHMARK` lines) | | | |

Startup overhead (~450 ms per JVM) is well inside the 10 s budget; JIT warm-up dominates the analysis time of a fresh JVM. Rule execution (CG-18) will add to it; re-measure then.

Run: `./mvnw -B -pl analyzer-worker -am verify` (JDK 21).
