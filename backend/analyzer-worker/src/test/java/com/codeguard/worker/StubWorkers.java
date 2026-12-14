package com.codeguard.worker;

import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/** Test-only misbehaving workers, launched as real JVMs through {@link WorkerLauncher}. Never shipped. */
final class StubWorkers {
    private StubWorkers() {}

    /** Ignores stdin and never answers: the 10 s deadline must kill it. */
    static final class Stall {
        public static void main(String[] args) throws InterruptedException {
            Thread.sleep(Long.MAX_VALUE);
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

    /** Writes 5 MiB of stdout, past the 4 MiB cap. */
    static final class Flood {
        public static void main(String[] args) {
            PrintStream out = new PrintStream(System.out, false, StandardCharsets.UTF_8);
            String chunk = "x".repeat(1024);
            for (int i = 0; i < 5 * 1024; i++) out.print(chunk);
            out.flush();
        }
    }

    static final class WrongVersion {
        public static void main(String[] args) {
            System.out.print("{\"protocolVersion\":2,\"result\":null}");
        }
    }
}
