package com.codeguard.worker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.contract.AnalysisStatus;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleExecutionStatus;
import com.codeguard.core.contract.WorkerRequest;
import com.codeguard.worker.WorkerLauncher.Kind;
import com.codeguard.worker.WorkerLauncher.Outcome;
import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every test starts a real JVM process; nothing runs in-process. */
class WorkerLauncherTest {
    private static final String CP = System.getProperty("java.class.path");
    private static final String VALID = "public class Hello {\n    public static void main(String[] args) {\n        System.out.println(\"hi\");\n    }\n}\n";

    @TempDir Path tempBase;

    private Outcome run(Class<?> main, String source) {
        return new WorkerLauncher(CP, main.getName(), tempBase).run(request(source));
    }

    private static WorkerRequest request(String source) {
        return new WorkerRequest(WorkerRequest.PROTOCOL_VERSION, UUID.randomUUID(), "Hello.java", source);
    }

    private static RuleExecutionStatus status(Outcome outcome, String ruleId) {
        return outcome.result().ruleStatuses().stream().filter(s -> s.ruleId().equals(ruleId)).findFirst().orElseThrow().status();
    }

    @AfterEach
    void noWorkerLeftBehind() throws IOException {
        assertFalse(ProcessHandle.current().children().anyMatch(ProcessHandle::isAlive), "worker process still alive");
        try (Stream<Path> left = Files.list(tempBase)) {
            assertEquals(0, left.count(), "worker temp directory not cleaned up");
        }
    }

    @Test
    void realWorkerParsesAndReturnsContractResult() {
        WorkerRequest request = request(VALID);
        Outcome outcome = new WorkerLauncher(CP, WorkerMain.class.getName(), tempBase).run(request);

        assertEquals(Kind.OK, outcome.kind(), outcome.detail());
        assertTrue(outcome.workerTerminated());
        assertEquals(request.analysisId(), outcome.result().analysisId());
        assertEquals("Hello.java", outcome.result().fileName());
        // PARTIAL until every catalog rule is implemented; the rules that exist really ran.
        assertEquals(AnalysisStatus.PARTIAL, outcome.result().status());
        assertEquals(RuleCatalog.V1.size(), outcome.result().ruleStatuses().size());
        assertEquals(RuleExecutionStatus.EXECUTED, status(outcome, "SYN-01"));
        assertEquals(RuleExecutionStatus.EXECUTED, status(outcome, "VAR-01"));
        assertTrue(outcome.result().defects().stream().noneMatch(d -> d.category() == Category.SYNTAX));
    }

    @Test
    void syntaxErrorYieldsCompilerFindingsAndAstLimitation() {
        Outcome outcome = run(WorkerMain.class, "public class Broken { void m( { }");
        assertEquals(Kind.OK, outcome.kind(), outcome.detail());
        assertTrue(outcome.result().limitations().stream().anyMatch(l -> l.code().equals("AST_UNAVAILABLE")));
        assertTrue(outcome.result().defects().stream().anyMatch(d -> d.category() == Category.SYNTAX));
        assertEquals(RuleExecutionStatus.SKIPPED, status(outcome, "VAR-01"));
    }

    @Test
    void deeplyNestedSourceDoesNotCrashTheWorker() {
        String source = "class A { int x = " + "(".repeat(20_000) + "1" + ")".repeat(20_000) + "; }";
        Outcome outcome = run(WorkerMain.class, source);
        assertEquals(Kind.OK, outcome.kind(), outcome.detail());
        assertEquals(RuleCatalog.V1.size(), outcome.result().ruleStatuses().size());
    }

    @Test
    void submittedCodeIsNeverExecuted() {
        // If the worker ran this class, the process would exit 42 instead of answering.
        Outcome outcome = run(WorkerMain.class, "class Evil { static { System.exit(42); } public static void main(String[] a) { System.exit(42); } }");
        assertEquals(Kind.OK, outcome.kind(), outcome.detail());
        assertEquals(0, outcome.exitCode());
    }

    @Test
    void workerRejectsRequestOverLimits() {
        Outcome outcome = run(WorkerMain.class, "x".repeat(128 * 1024 + 1));
        assertEquals(Kind.EXIT_NONZERO, outcome.kind());
        assertEquals(WorkerMain.EXIT_BAD_REQUEST, outcome.exitCode());
        assertNull(outcome.result());
    }

    @Test
    void stallIsKilledAtTenSecondDeadline() {
        // 120 KiB never read by the stub: more than an OS pipe buffer, so the stdin write blocks until the kill.
        long start = System.nanoTime();
        Outcome outcome = run(StubWorkers.Stall.class, "x".repeat(120 * 1024));
        long ms = (System.nanoTime() - start) / 1_000_000;

        System.out.println("DEADLINE " + outcome.detail() + "; run() returned at " + ms + " ms");
        assertEquals(Kind.TIMEOUT, outcome.kind());
        assertTrue(outcome.workerTerminated(), outcome.detail());
        assertNull(outcome.survivor());
        assertFalse(ProcessHandle.current().children().anyMatch(ProcessHandle::isAlive), "worker alive after run() returned");
        // 1 s covers detection, kill, reaping and cleanup on slow CI runners; measured ~70 ms.
        assertTrue(ms >= 10_000 && ms < 11_000, "took " + ms + " ms");
    }

    @Test
    void crashIsReportedAndLauncherKeepsWorking() {
        Outcome crash = run(StubWorkers.Crash.class, VALID);
        assertEquals(Kind.EXIT_NONZERO, crash.kind());
        assertEquals(3, crash.exitCode());
        assertTrue(crash.workerTerminated());
        assertTrue(crash.stderr().contains("stub crash"));

        assertEquals(Kind.OK, run(WorkerMain.class, VALID).kind());
    }

    @Test
    void unexpectedLaunchExceptionIsAnOutcomeNotAThrow() {
        // A null class path makes the launcher itself throw; callers must still learn that no worker is alive.
        Outcome outcome = new WorkerLauncher(null, WorkerMain.class.getName(), tempBase).run(request(VALID));
        assertEquals(Kind.LAUNCH_FAILED, outcome.kind());
        assertTrue(outcome.workerTerminated());
    }

    @Test
    void exceptionDuringCleanupIsAnOutcomeNotAThrow() throws Exception {
        // A temp base inside a zip has no java.io.File: both the launch and the cleanup in finally throw.
        try (FileSystem zip = FileSystems.newFileSystem(tempBase.resolve("base.zip"), Map.of("create", "true"))) {
            Outcome outcome = new WorkerLauncher(CP, WorkerMain.class.getName(), zip.getPath("/")).run(request(VALID));
            assertEquals(Kind.LAUNCH_FAILED, outcome.kind());
            assertTrue(outcome.workerTerminated());
        }
        Files.delete(tempBase.resolve("base.zip"));
    }

    @Test
    void interruptedLaunchKillsTheWorkerBeforeReturning() throws Exception {
        CompletableFuture<Outcome> result = new CompletableFuture<>();
        Thread caller = Thread.ofPlatform().start(() -> result.complete(run(StubWorkers.Stall.class, VALID)));
        while (ProcessHandle.current().children().noneMatch(ProcessHandle::isAlive)) Thread.sleep(20);
        caller.interrupt();
        Outcome outcome = result.get(8, TimeUnit.SECONDS);
        assertEquals(Kind.LAUNCH_FAILED, outcome.kind());
        assertTrue(outcome.workerTerminated());
    }

    @Test
    void malformedOutputIsRejected() {
        assertEquals(Kind.MALFORMED_OUTPUT, run(StubWorkers.Garbage.class, VALID).kind());
    }

    @Test
    void wrongProtocolVersionIsRejected() {
        assertEquals(Kind.MALFORMED_OUTPUT, run(StubWorkers.WrongVersion.class, VALID).kind());
    }

    @Test
    void oversizedOutputIsRejected() {
        long start = System.nanoTime();
        Outcome outcome = run(StubWorkers.Flood.class, VALID);
        long ms = (System.nanoTime() - start) / 1_000_000;

        assertEquals(Kind.OUTPUT_TOO_LARGE, outcome.kind());
        assertTrue(outcome.workerTerminated());
        assertTrue(ms < 10_000, "cap must kill before the deadline, took " + ms + " ms");
        assertTrue(outcome.stderr().length() <= WorkerLauncher.MAX_STDERR_BYTES);
    }

    /** Evidence for docs, not a gate: prints wall-clock per launch and in-worker analysis time. */
    @Test
    void benchmarkStartupAndAnalysis() throws IOException {
        String large = Files.readString(Path.of("src/test/resources/Benchmark.java"));
        for (String[] c : new String[][] {{"small", VALID}, {"large", large}}) {
            long[] wall = new long[5];
            long[] analysis = new long[5];
            for (int i = 0; i < wall.length; i++) {
                long start = System.nanoTime();
                Outcome outcome = run(WorkerMain.class, c[1]);
                wall[i] = (System.nanoTime() - start) / 1_000_000;
                assertNotNull(outcome.result(), outcome.detail());
                analysis[i] = outcome.result().durationMs();
            }
            Arrays.sort(wall);
            Arrays.sort(analysis);
            System.out.printf("BENCHMARK %s (%d lines): wall ms min=%d median=%d max=%d; in-worker analysis ms median=%d%n",
                    c[0], c[1].lines().count(), wall[0], wall[2], wall[4], analysis[2]);
        }
    }
}
