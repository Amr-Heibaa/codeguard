package com.codeguard.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.codeguard.core.contract.AnalysisRequest;
import com.codeguard.worker.WorkerLauncher;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.ResponseEntity;


/** HTTP over a real socket with real worker JVMs, some of them misbehaving stubs. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class RealWorkerRecoveryTest {
    private static final AtomicReference<String> MAIN = new AtomicReference<>();
    @TempDir static Path temp;

    @Autowired TestRestTemplate http;
    @LocalServerPort int port;

    @TestConfiguration
    static class StubbableWorker {
        @Bean
        @Primary
        Worker stubbableWorker() {
            return request -> new WorkerLauncher(System.getProperty("java.class.path"), MAIN.get(), temp).run(request);
        }
    }

    static final class Stall {
        static volatile long sink;

        public static void main(String[] args) {
            while (true) sink++;
        }
    }

    static final class Crash {
        public static void main(String[] args) {
            System.exit(3);
        }
    }

    static final class Garbage {
        public static void main(String[] args) {
            System.out.print("this is not json");
        }
    }

    @Test
    void stalledWorkerIs504WhileOthersGet429AndNextAnalysisWorks() throws Exception {
        MAIN.set(Stall.class.getName());
        long start = System.nanoTime();
        CompletableFuture<ResponseEntity<String>> stalled = CompletableFuture.supplyAsync(this::analyze);
        while (ProcessHandle.current().children().noneMatch(ProcessHandle::isAlive)) {
            assertThat(stalled.isDone()).isFalse();
            Thread.sleep(20);
        }
        expect(analyze(), 429, "ANALYZER_BUSY");
        expect(stalled.get(), 504, "ANALYSIS_TIMEOUT");
        assertThat((System.nanoTime() - start) / 1_000_000).isBetween(10_000L, 12_000L);
        expectRecovery();
    }

    @Test
    void crashedWorkerIs500AndNextAnalysisWorks() {
        MAIN.set(Crash.class.getName());
        expect(analyze(), 500, "INTERNAL_ERROR");
        expectRecovery();
    }

    @Test
    void malformedWorkerOutputIs500AndNextAnalysisWorks() {
        MAIN.set(Garbage.class.getName());
        expect(analyze(), 500, "INTERNAL_ERROR");
        expectRecovery();
    }

    /** The client announces 100 bytes and stops after one: its fault, so 400, and no worker is started. */
    @Test
    void truncatedBodyIs400() throws Exception {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
            socket.getOutputStream().write(("POST /api/v1/analyses HTTP/1.1\r\nHost: localhost\r\n"
                    + "Content-Type: application/json\r\nContent-Length: 100\r\nConnection: close\r\n\r\n{").getBytes(StandardCharsets.US_ASCII));
            socket.shutdownOutput();
            assertThat(new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8))
                    .startsWith("HTTP/1.1 400").contains("INVALID_REQUEST");
        }
    }

    private void expectRecovery() {
        assertThat(ProcessHandle.current().children().anyMatch(ProcessHandle::isAlive)).isFalse();
        MAIN.set("com.codeguard.worker.WorkerMain");
        expect(analyze(), 200, "SYN-01");
        assertThat(temp).isEmptyDirectory();
    }

    private ResponseEntity<String> analyze() {
        return http.postForEntity("/api/v1/analyses", new AnalysisRequest("A.java", "class A { int x = 1 }"), String.class);
    }

    private static void expect(ResponseEntity<String> response, int status, String bodyPart) {
        assertThat(response.getStatusCode().value()).isEqualTo(status);
        assertThat(response.getBody()).contains(bodyPart);
    }
}
