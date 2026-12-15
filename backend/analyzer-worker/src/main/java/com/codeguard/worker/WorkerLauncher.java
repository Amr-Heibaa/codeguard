package com.codeguard.worker;

import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.WorkerRequest;
import com.codeguard.core.contract.WorkerResponse;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Starts one worker JVM per analysis and supervises it (D-039, D-046): fixed command line without a shell, minimal
 * environment, empty private working directory, finite heap, capped stdout/stderr, hard kill at the 10 s deadline and
 * cleanup on every path.
 * Transport only: {@link Kind#OK} means a valid response arrived; the analysis itself may still be FAILED or PARTIAL. Never throws for worker failures: the caller (CG-17) maps {@link Outcome} to HTTP.
 * Process separation is not a security sandbox; see analyzer-worker/README.md.
 */
public final class WorkerLauncher {
    public static final Duration DEADLINE = Duration.ofSeconds(10);
    public static final int MAX_STDOUT_BYTES = 4 * 1024 * 1024;
    public static final int MAX_STDERR_BYTES = 64 * 1024;
    /** Fixed JVM flags; the only variable parts of the command are server-controlled (class path, temp dir). */
    static final List<String> JVM_FLAGS = List.of(
            "-Xms32m", "-Xmx256m", "-Xss2m", "-XX:+UseSerialGC", "-XX:+ExitOnOutOfMemoryError", "-XX:-UsePerfData",
            "-Dfile.encoding=UTF-8", "-Djava.awt.headless=true");

    public enum Kind { OK, TIMEOUT, EXIT_NONZERO, MALFORMED_OUTPUT, OUTPUT_TOO_LARGE, LAUNCH_FAILED }

    /**
     * {@code result} is non-null only for OK. {@code stderr} is capped, operational only and must not be persisted.
     * {@code survivor} is null when the worker process was confirmed dead before {@code run()} returned; otherwise it is
     * the still-running worker and the caller must fail closed until {@code survivor.isAlive()} is false (README, CG-17).
     */
    public record Outcome(Kind kind, AnalysisResult result, int exitCode, String stderr, String detail, ProcessHandle survivor) {
        Outcome(Kind kind, AnalysisResult result, int exitCode, String stderr, String detail) {
            this(kind, result, exitCode, stderr, detail, null);
        }

        public boolean workerTerminated() {
            return survivor == null;
        }
    }

    private final String classPath;
    private final String mainClass;
    private final Path tempBase;

    /** All arguments come from server configuration, never from a request. */
    public WorkerLauncher(String classPath, String mainClass, Path tempBase) {
        this.classPath = classPath;
        this.mainClass = mainClass;
        this.tempBase = tempBase;
    }

    /** The real worker, with the given class path (must contain analyzer-worker and its dependencies as plain jars/dirs). */
    public static WorkerLauncher forWorkerMain(String classPath) {
        return new WorkerLauncher(classPath, WorkerMain.class.getName(), Path.of(System.getProperty("java.io.tmpdir")));
    }

    public Outcome run(WorkerRequest request) {
        Process[] started = new Process[1];
        Outcome o;
        try {
            o = supervise(request, started);
        } catch (RuntimeException e) {
            // Caught out here so that an exception thrown by the cleanup itself is also reported with the worker's real state.
            o = new Outcome(Kind.LAUNCH_FAILED, null, -1, "", e.getClass().getSimpleName());
        }
        // Checked after supervise()'s finally block has killed and reaped: this is the state the caller inherits.
        ProcessHandle survivor = started[0] != null && started[0].isAlive() ? started[0].toHandle() : null;
        return new Outcome(o.kind(), o.result(), o.exitCode(), o.stderr(), o.detail(), survivor);
    }

    private Outcome supervise(WorkerRequest request, Process[] started) {
        // The deadline covers everything from here: temp dir, process creation, JVM startup, IPC and analysis.
        long start = System.nanoTime();
        long deadline = start + DEADLINE.toNanos();
        Path workDir = null;
        Process process = null;
        ExecutorService io = Executors.newVirtualThreadPerTaskExecutor();
        try {
            byte[] input = WorkerMain.JSON.writeValueAsBytes(request);
            workDir = Files.createTempDirectory(tempBase, "codeguard-worker-");
            List<String> command = new ArrayList<>();
            command.add(Path.of(System.getProperty("java.home"), "bin", isWindows() ? "java.exe" : "java").toString());
            command.addAll(JVM_FLAGS);
            command.add("-Djava.io.tmpdir=" + workDir);
            command.addAll(List.of("-cp", classPath, mainClass));
            ProcessBuilder builder = new ProcessBuilder(command).directory(workDir.toFile());
            minimalEnvironment(builder.environment());
            Process p = process = started[0] = builder.start();

            // Pipes are serviced concurrently so a worker that never reads stdin or floods stdout cannot block the deadline.
            io.submit(() -> {
                try (OutputStream stdin = p.getOutputStream()) {
                    stdin.write(input);
                }
                return null;
            });
            Future<byte[]> stdout = io.submit(() -> {
                byte[] bytes = p.getInputStream().readNBytes(MAX_STDOUT_BYTES + 1);
                if (bytes.length > MAX_STDOUT_BYTES) kill(p);
                return bytes;
            });
            Future<String> stderr = io.submit(() -> readCapped(p.getErrorStream(), MAX_STDERR_BYTES));

            if (!p.waitFor(deadline - System.nanoTime(), TimeUnit.NANOSECONDS)) {
                long detectedMs = (System.nanoTime() - start) / 1_000_000;
                kill(p);
                long goneMs = (System.nanoTime() - start) / 1_000_000;
                return new Outcome(Kind.TIMEOUT, null, -1, await(stderr, ""), "Deadline: detected at " + detectedMs
                        + " ms, process " + (p.isAlive() ? "STILL ALIVE" : "terminated") + " at " + goneMs + " ms");
            }
            byte[] out = await(stdout, new byte[0]);
            String err = await(stderr, "");
            int exit = p.exitValue();
            if (out.length > MAX_STDOUT_BYTES) return new Outcome(Kind.OUTPUT_TOO_LARGE, null, exit, err, "stdout over " + MAX_STDOUT_BYTES + " bytes");
            if (exit != 0) return new Outcome(Kind.EXIT_NONZERO, null, exit, err, "Worker exited with " + exit);
            return parse(out, request, err);
        } catch (IOException e) {
            return new Outcome(Kind.LAUNCH_FAILED, null, -1, "", e.getClass().getSimpleName());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Outcome(Kind.LAUNCH_FAILED, null, -1, "", "Interrupted");
        } finally {
            // Kill before closing the executor: close() waits for the pipe readers, which end only when the process is gone.
            if (process != null) kill(process);
            // A survivor keeps its pipes open, so close() would block forever; let the readers end when it dies.
            if (process != null && process.isAlive()) io.shutdown();
            else io.close();
            deleteQuietly(workDir);
        }
    }

    private static Outcome parse(byte[] out, WorkerRequest request, String err) {
        WorkerResponse response;
        try {
            response = WorkerMain.JSON.readValue(out, WorkerResponse.class);
        } catch (IOException | RuntimeException e) {
            return new Outcome(Kind.MALFORMED_OUTPUT, null, 0, err, "stdout is not a valid WorkerResponse");
        }
        if (response.protocolVersion() != WorkerRequest.PROTOCOL_VERSION || response.result() == null
                || !request.analysisId().equals(response.result().analysisId())) {
            return new Outcome(Kind.MALFORMED_OUTPUT, null, 0, err, "Protocol version or analysisId mismatch");
        }
        return new Outcome(Kind.OK, response.result(), 0, err, "OK");
    }

    /** No inherited JAVA_TOOL_OPTIONS, CLASSPATH or secrets; Windows needs SystemRoot to start a JVM. */
    private static void minimalEnvironment(Map<String, String> env) {
        String systemRoot = env.get("SystemRoot");
        env.clear();
        if (systemRoot != null) env.put("SystemRoot", systemRoot);
    }

    private static String readCapped(InputStream in, int max) throws IOException {
        byte[] kept = in.readNBytes(max);
        in.transferTo(OutputStream.nullOutputStream());
        return new String(kept, StandardCharsets.UTF_8);
    }

    private static void kill(Process p) {
        p.descendants().forEach(ProcessHandle::destroyForcibly);
        p.destroyForcibly();
        // An interrupted caller must still wait for the process to die: waitFor throws at once while the flag is set.
        boolean interrupted = Thread.interrupted();
        try {
            p.waitFor(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            interrupted = true;
        }
        if (interrupted) Thread.currentThread().interrupt();
    }

    private static <T> T await(Future<T> future, T fallback) {
        try {
            return future.get(2, TimeUnit.SECONDS);
        } catch (Exception e) {
            return fallback;
        }
    }

    private static void deleteQuietly(Path dir) {
        if (dir == null) return;
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
        } catch (IOException ignored) {
            // Best effort: the directory is empty by design (source only travels over stdin).
        }
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").startsWith("Windows");
    }
}
