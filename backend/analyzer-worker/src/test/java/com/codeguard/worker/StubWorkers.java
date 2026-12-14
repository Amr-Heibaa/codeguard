package com.codeguard.worker;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/** Test-only misbehaving workers, launched as real JVMs through {@link WorkerLauncher}. Never shipped. */
final class StubWorkers {
    private StubWorkers() {}

    /** Runaway "analysis": ignores stdin and spins the CPU forever; the 10 s deadline must kill it. */
    static final class Stall {
        static volatile long sink;

        public static void main(String[] args) {
            while (true) sink++;
        }
    }

    static final class Crash {
        public static void main(String[] args) {
            System.err.println("stub crash");
            System.exit(3);
        }
    }

    static final class Garbage {
        public static void main(String[] args) {
            System.out.print("this is not json");
        }
    }

    /** Writes 5 MiB to stderr (drained, kept 64 KiB), then never stops writing stdout: the 4 MiB cap must kill it. */
    static final class Flood {
        public static void main(String[] args) {
            PrintStream err = new PrintStream(System.err, false, StandardCharsets.UTF_8);
            PrintStream out = new PrintStream(System.out, false, StandardCharsets.UTF_8);
            String chunk = "x".repeat(1024);
            for (int i = 0; i < 5 * 1024; i++) err.print(chunk);
            err.flush();
            while (true) out.print(chunk);
        }
    }

    static final class WrongVersion {
        public static void main(String[] args) {
            System.out.print("{\"protocolVersion\":2,\"result\":null}");
        }
    }
}
