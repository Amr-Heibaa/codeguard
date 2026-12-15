package com.codeguard.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.WorkerRequest;
import com.codeguard.worker.WorkerLauncher.Kind;
import com.codeguard.worker.WorkerLauncher.Outcome;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** HTTP behaviour of both endpoints against the frozen v1 fixtures, with the worker JVM mocked. */
@SpringBootTest
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class AnalysisApiTest {
    private static final Path FIXTURES = Path.of("../../docs/architecture/fixtures");
    private static final String URL = "/api/v1/analyses";
    private static final String SECRET = "SECRET_SOURCE_MARKER";

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired AnalysisController controller;
    @MockitoBean Worker worker;

    @ParameterizedTest
    @ValueSource(strings = {"complete", "partial", "failed"})
    void validResultIsReturnedUnchangedWith200(String fixture) throws Exception {
        String body = fixture(fixture + ".example.json");
        when(worker.run(any())).thenReturn(ok(body));
        analyze(fixture("request.example.json")).andExpect(status().isOk()).andExpect(content().json(body, JsonCompareMode.STRICT));
    }

    @Test
    void workerReceivesTheRequestAsSubmitted() throws Exception {
        when(worker.run(any())).thenAnswer(call -> {
            WorkerRequest r = call.getArgument(0);
            assertThat(r.protocolVersion()).isEqualTo(1);
            assertThat(r.analysisId()).isNotNull();
            assertThat(r.fileName()).isEqualTo("A.java");
            assertThat(r.sourceCode()).isEqualTo("class A { String s = \"é😀\"; }\r\n");
            return ok(fixture("complete.example.json"));
        });
        analyze(request("A.java", "class A { String s = \"é😀\"; }\r\n")).andExpect(status().isOk());
    }

    @Test
    void invalidRequestFixturesNeverReachTheWorker() throws Exception {
        when(worker.run(any())).thenReturn(ok(fixture("complete.example.json")));
        for (JsonNode c : json.readTree(fixture("request.invalid.json"))) {
            ResultActions response = analyze(c.get("request").toString());
            if (c.get("expectedCode").asText().equals("VALID")) response.andExpect(status().isOk());
            else expectError(response, 400, c.get("expectedCode").asText());
        }
        verify(worker).run(any());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "", "null", "[]", "{", "\"text\"",
        "{\"fileName\":\"A.java\",\"sourceCode\":\"class A {}\",\"extra\":1}",
        "{\"fileName\":\"A.java\",\"sourceCode\":\"class A {}\"} trailing",
        "{\"fileName\":\"A.java\",\"sourceCode\":123}",
        "{\"fileName\":\"A.java\",\"sourceCode\":true}",
        "{\"fileName\":\"A.java\",\"sourceCode\":\"class A { char c = '\\ud800'; }\"}"})
    void malformedBodyIs400(String body) throws Exception {
        expectError(analyze(body), 400, "INVALID_REQUEST");
        verify(worker, never()).run(any());
    }

    /** Bytes that start like UTF-32: Jackson reports these as a plain IOException, not a parse error. */
    @Test
    void undecodableBodyIs400() throws Exception {
        byte[] body = {0, 0, 0, '{', (byte) 0x7F, (byte) 0xFF, (byte) 0xFF, (byte) 0xFF};
        expectError(mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body)), 400, "INVALID_REQUEST");
    }

    @Test
    void unacceptableAcceptHeaderStillGetsTheErrorEnvelope() throws Exception {
        expectError(mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).accept(MediaType.TEXT_HTML)
                .content(fixture("request.example.json"))), 406, "INVALID_REQUEST");
        expectError(mvc.perform(get("/api/v1/unknown").accept(MediaType.TEXT_HTML)), 404, "INVALID_REQUEST");
        verify(worker, never()).run(any());
    }

    /** At the raw cap the body is parsed; one byte more is refused, and no further byte is ever read. */
    @Test
    void bodyReadStopsAtTheCap() throws Exception {
        when(worker.run(any())).thenReturn(ok(fixture("complete.example.json")));
        int cap = 6 * 128 * 1024 + 4096;
        String request = fixture("request.example.json");
        String atCap = request + " ".repeat(cap - request.getBytes(StandardCharsets.UTF_8).length);
        analyze(atCap).andExpect(status().isOk());
        expectError(analyze(atCap + " "), 413, "SOURCE_TOO_LARGE");

        AtomicLong read = new AtomicLong();
        InputStream endless = new InputStream() {
            @Override
            public int read() {
                read.incrementAndGet();
                return ' ';
            }
        };
        assertThat(controller.analyze(endless).getStatusCode().value()).isEqualTo(413);
        assertThat(read.get()).isEqualTo(cap + 1);
    }

    @Test
    void nonJsonContentTypeIs400() throws Exception {
        expectError(mvc.perform(post(URL).contentType(MediaType.TEXT_PLAIN).content(fixture("request.example.json"))),
                400, "INVALID_REQUEST");
        verify(worker, never()).run(any());
    }

    @Test
    void limitsAreInclusiveAndExceedingThemIs413() throws Exception {
        when(worker.run(any())).thenReturn(ok(fixture("complete.example.json")));
        analyze(request("A.java", "é".repeat(65_536))).andExpect(status().isOk());
        analyze(request("A.java", "x\n".repeat(5_000))).andExpect(status().isOk());
        // Every character escaped as \\uXXXX: the limit applies to the decoded source, not the JSON body.
        analyze("{\"fileName\":\"A.java\",\"sourceCode\":\"" + "\\u0041".repeat(131_072) + "\"}").andExpect(status().isOk());

        expectError(analyze(request("A.java", "é".repeat(65_536) + "x")), 413, "SOURCE_TOO_LARGE");
        expectError(analyze(request("A.java", "x\n".repeat(5_001))), 413, "SOURCE_TOO_LARGE");
        // Over the raw body cap: rejected without parsing.
        expectError(analyze(request("A.java", "x".repeat(1_000_000))), 413, "SOURCE_TOO_LARGE");
    }

    @Test
    void timeoutIs504ThenNextAnalysisRuns() throws Exception {
        when(worker.run(any())).thenReturn(failure(Kind.TIMEOUT, null), ok(fixture("complete.example.json")));
        expectError(analyze(fixture("request.example.json")), 504, "ANALYSIS_TIMEOUT");
        analyze(fixture("request.example.json")).andExpect(status().isOk());
    }

    @ParameterizedTest
    @EnumSource(value = Kind.class, names = {"OK", "TIMEOUT"}, mode = EnumSource.Mode.EXCLUDE)
    void workerFailureIs500ThenNextAnalysisRuns(Kind kind) throws Exception {
        when(worker.run(any())).thenReturn(failure(kind, null), ok(fixture("complete.example.json")));
        expectError(analyze(fixture("request.example.json")), 500, "INTERNAL_ERROR");
        analyze(fixture("request.example.json")).andExpect(status().isOk());
    }

    @Test
    void secondConcurrentAnalysisIs429AndFirstCompletes() throws Exception {
        CountDownLatch running = new CountDownLatch(1);
        CountDownLatch finish = new CountDownLatch(1);
        when(worker.run(any())).thenAnswer(call -> {
            running.countDown();
            finish.await(10, TimeUnit.SECONDS);
            return ok(fixture("complete.example.json"));
        });
        CompletableFuture<Integer> first = CompletableFuture.supplyAsync(() -> {
            try {
                return analyze(fixture("request.example.json")).andReturn().getResponse().getStatus();
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        });
        try {
            assertThat(running.await(10, TimeUnit.SECONDS)).isTrue();
            expectError(analyze(fixture("request.example.json")), 429, "ANALYZER_BUSY");
            // Invalid input is still reported as such, and the catalog stays available.
            expectError(analyze("{"), 400, "INVALID_REQUEST");
            mvc.perform(get("/api/v1/rules")).andExpect(status().isOk());
        } finally {
            finish.countDown();
        }
        assertThat(first.get(10, TimeUnit.SECONDS)).isEqualTo(200);
        verify(worker).run(any());
        analyze(fixture("request.example.json")).andExpect(status().isOk());
    }

    @Test
    void survivingWorkerBlocksNewAnalysesUntilItExits(CapturedOutput output) throws Exception {
        ProcessHandle survivor = mock(ProcessHandle.class);
        CompletableFuture<ProcessHandle> exit = new CompletableFuture<>();
        when(survivor.onExit()).thenReturn(exit);
        when(worker.run(any())).thenReturn(failure(Kind.TIMEOUT, survivor), ok(fixture("complete.example.json")));

        expectError(analyze(fixture("request.example.json")), 504, "ANALYSIS_TIMEOUT");
        verify(survivor).destroyForcibly();
        expectError(analyze(fixture("request.example.json")), 429, "ANALYZER_BUSY");
        expectError(analyze(fixture("request.example.json")), 429, "ANALYZER_BUSY");
        verify(worker).run(any());

        exit.complete(survivor);
        analyze(fixture("request.example.json")).andExpect(status().isOk());
        assertThat(output).contains("termination unconfirmed");
    }

    /** The launcher never throws for worker failures; if it does, termination is unknown, so stay closed until a restart. */
    @ParameterizedTest
    @ValueSource(classes = {IllegalStateException.class, StackOverflowError.class})
    @DirtiesContext
    void unexpectedLauncherExceptionIs500AndFailsClosed(Class<? extends Throwable> type, CapturedOutput output) throws Exception {
        when(worker.run(any())).thenThrow(type.getConstructor(String.class).newInstance(SECRET));
        expectError(analyze(fixture("request.example.json")), 500, "INTERNAL_ERROR");
        expectError(analyze(fixture("request.example.json")), 429, "ANALYZER_BUSY");
        assertThat(output).contains("Request failed").doesNotContain(SECRET);
    }

    @Test
    void rulesEqualTheFrozenCatalog() throws Exception {
        mvc.perform(get("/api/v1/rules")).andExpect(status().isOk())
                .andExpect(content().json(fixture("rules.example.json"), JsonCompareMode.STRICT));
    }

    @Test
    void unknownPathAndMethodUseTheErrorEnvelope() throws Exception {
        expectError(mvc.perform(get("/api/v1/unknown")), 404, "INVALID_REQUEST");
        expectError(mvc.perform(delete(URL)), 405, "INVALID_REQUEST");
    }

    @ParameterizedTest
    @ValueSource(strings = {"http://localhost:5173", "http://127.0.0.1:5173"})
    void viteDevOriginIsAllowed(String origin) throws Exception {
        mvc.perform(options(URL).header("Origin", origin).header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "content-type"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", origin))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://evil.example", "http://localhost:3000", "https://localhost:5173", "null"})
    void otherOriginsAreRejectedBeforeAnalysis(String origin) throws Exception {
        mvc.perform(post(URL).header("Origin", origin).contentType(MediaType.APPLICATION_JSON)
                        .content(fixture("request.example.json")))
                .andExpect(status().isForbidden()).andExpect(header().doesNotExist("Access-Control-Allow-Origin"));
        verify(worker, never()).run(any());
    }

    @Test
    void sourceIsNeitherLoggedNorEchoedOnFailure(CapturedOutput output) throws Exception {
        String valid = request("A.java", "class A { String s = \"" + SECRET + "\"; }");
        when(worker.run(any())).thenReturn(new Outcome(Kind.EXIT_NONZERO, null, 1, SECRET, SECRET, null));
        for (String body : new String[] {valid, "{\"" + SECRET + "\":1}", "{\"sourceCode\":" + SECRET + "}"}) {
            assertThat(analyze(body).andReturn().getResponse().getContentAsString()).contains("code").doesNotContain(SECRET);
        }
        assertThat(output).contains("EXIT_NONZERO").doesNotContain(SECRET);
    }

    private ResultActions analyze(String body) throws Exception {
        return mvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private static void expectError(ResultActions response, int status, String code) throws Exception {
        response.andExpect(status().is(status)).andExpect(jsonPath("$.code").value(code))
                .andExpect(jsonPath("$.message").isNotEmpty()).andExpect(jsonPath("$.length()").value(2));
    }

    private String request(String fileName, String source) throws Exception {
        return json.writeValueAsString(Map.of("fileName", fileName, "sourceCode", source));
    }

    private Outcome ok(String result) throws Exception {
        return new Outcome(Kind.OK, json.readValue(result, AnalysisResult.class), 0, "", "OK", null);
    }

    private static Outcome failure(Kind kind, ProcessHandle survivor) {
        return new Outcome(kind, null, -1, "", "", survivor);
    }

    private static String fixture(String name) throws Exception {
        return Files.readString(FIXTURES.resolve(name));
    }
}
