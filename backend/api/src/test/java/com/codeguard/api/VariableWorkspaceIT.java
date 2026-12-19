package com.codeguard.api;

import static org.assertj.core.api.Assertions.assertThat;

import com.codeguard.core.contract.AnalysisRequest;
import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.AnalysisStatus;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.RuleExecutionStatus;
import com.codeguard.core.contract.RuleStatus;
import com.codeguard.core.contract.Severity;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * CG-30: variable rules and editor input through the packaged jar ({@code java -jar}) and the real worker JVM.
 * Test IDs refer to docs/testing/TEST_CASES.csv.
 */
class VariableWorkspaceIT {
    private static final Path JAR = Path.of(System.getProperty("api.jar"));
    private static final Path SAMPLES = Path.of("../../samples");
    private static final ObjectMapper JSON = JsonMapper.builder().findAndAddModules().build();
    private static final int MAX_BYTES = 131_072;
    private static final int MAX_LINES = 5_000;

    @TempDir static Path dir;
    private static Process server;
    private static int port;
    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeAll
    static void startServer() throws Exception {
        Path log = dir.resolve("server.log");
        Path tmp = Files.createDirectory(dir.resolve("tmp"));
        server = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Djava.io.tmpdir=" + tmp, "-jar", JAR.toString(), "--server.port=0")
                .directory(dir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        Pattern started = Pattern.compile("Tomcat started on port (\\d+)");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (true) {
            Matcher m = started.matcher(Files.readString(log));
            if (m.find()) {
                port = Integer.parseInt(m.group(1));
                return;
            }
            assertThat(server.isAlive() && System.nanoTime() < deadline).as("server start:\n" + Files.readString(log)).isTrue();
            Thread.sleep(100);
        }
    }

    @AfterAll
    static void stopServer() throws Exception {
        if (server != null) server.destroyForcibly().waitFor();
    }

    @DisplayName("TC-007, 009, 011, 013, 015: each variable sample reports its rule at the expected line")
    @ParameterizedTest(name = "{0}")
    @CsvSource({
        "UnusedLocal.java,           VAR-01, 3, LOW,      DEFINITE,  COMPLETE, ''",
        "UndefinedVariable.java,     VAR-02, 3, CRITICAL, DEFINITE,  PARTIAL,  FLOW_ANALYSIS_SKIPPED",
        "UninitializedVariable.java, VAR-03, 7, CRITICAL, DEFINITE,  COMPLETE, ''",
        "IncompatibleType.java,      VAR-04, 3, CRITICAL, DEFINITE,  PARTIAL,  FLOW_ANALYSIS_SKIPPED",
        "UnsafeConversion.java,      VAR-05, 3, MEDIUM,   POTENTIAL, COMPLETE, ''",
    })
    void variableSample(String file, String ruleId, int line, Severity severity, Confidence confidence,
            AnalysisStatus status, String limitation) throws Exception {
        AnalysisResult result = result(file, Files.readString(SAMPLES.resolve("variables").resolve(file)));
        assertThat(result.defects()).singleElement().satisfies(d -> {
            assertThat(d.ruleId()).isEqualTo(ruleId);
            assertThat(d.location().startLine()).isEqualTo(line);
            assertThat(d.severity()).isEqualTo(severity);
            assertThat(d.confidence()).isEqualTo(confidence);
            assertThat(d.fileName()).isEqualTo(file);
        });
        assertThat(statuses(result).get(ruleId)).isEqualTo(RuleExecutionStatus.EXECUTED);
        assertThat(result.status()).isEqualTo(status);
        if (!limitation.isEmpty()) assertThat(result.limitations()).extracting(Limitation::code).contains(limitation);
    }

    @Test
    @DisplayName("TC-008, 010, 012, 014, 016: the corrected sample has no variable finding and every VAR rule ran")
    void correctedVariablesAreClean() throws Exception {
        AnalysisResult result = result("CorrectedVariables.java", Files.readString(SAMPLES.resolve("valid/CorrectedVariables.java")));
        assertThat(result.status()).isEqualTo(AnalysisStatus.COMPLETE);
        assertThat(result.defects()).isEmpty();
        assertThat(statuses(result)).containsAllEntriesOf(Map.of("VAR-01", RuleExecutionStatus.EXECUTED,
                "VAR-02", RuleExecutionStatus.EXECUTED, "VAR-03", RuleExecutionStatus.EXECUTED,
                "VAR-04", RuleExecutionStatus.EXECUTED, "VAR-05", RuleExecutionStatus.EXECUTED));
    }

    @Test
    @DisplayName("Mixed: VAR-01, VAR-03 and VAR-05 together in a file that compiles")
    void mixedFlowFile() throws Exception {
        String source = """
                class MixedFlow {
                    int run(long big, boolean flag) {
                        int unused = 1;
                        int result;
                        if (flag) {
                            result = 2;
                        }
                        int narrowed = (int) big;
                        return result + narrowed;
                    }
                }
                """;
        AnalysisResult result = result("MixedFlow.java", source);
        assertThat(result.status()).isEqualTo(AnalysisStatus.COMPLETE);
        assertThat(findings(result)).containsExactly("VAR-01@3", "VAR-03@9", "VAR-05@8");
    }

    @Test
    @DisplayName("Mixed: VAR-02 and VAR-04 skip flow analysis (VAR-03) but VAR-01 still reports")
    void mixedAttributionFile() throws Exception {
        String source = """
                class MixedAttr {
                    int run() {
                        int unused = 1;
                        int amount = "ten";
                        return amount + bonus;
                    }
                }
                """;
        AnalysisResult result = result("MixedAttr.java", source);
        assertThat(result.status()).isEqualTo(AnalysisStatus.PARTIAL);
        assertThat(findings(result)).containsExactly("VAR-01@3", "VAR-02@5", "VAR-04@4");
        assertThat(statuses(result).get("VAR-03")).isEqualTo(RuleExecutionStatus.SKIPPED);
        assertThat(result.limitations()).extracting(Limitation::code).contains("FLOW_ANALYSIS_SKIPPED");
    }

    @Test
    @DisplayName("TC-061: same-name variables in sibling blocks, a local shadowing a field, write-only and lambda locals")
    void shadowingKeepsDeclarationIdentity() throws Exception {
        String source = """
                class Shadowing {
                    int x = 1;
                    int m(boolean flag) {
                        if (flag) {
                            int y = 2;
                            return y;
                        } else {
                            int y = 3;
                        }
                        int x = 4;
                        int w;
                        w = 5;
                        Runnable r = () -> { int z = 6; };
                        r.run();
                        return 0;
                    }
                }
                """;
        // Line 5's y is read, so only the unused y at line 8 is reported; field x (line 2) is never a VAR-01.
        assertThat(findings(result("Shadowing.java", source))).containsExactly("VAR-01@10", "VAR-01@11", "VAR-01@13", "VAR-01@8");
    }

    @Test
    @DisplayName("TC-048: a name from a missing import is a limitation, not VAR-02; a real undefined name still is")
    void missingImportIsNotAnUndefinedVariable() throws Exception {
        String source = """
                import org.example.Missing;

                class External {
                    int m() {
                        return Missing.count() + nowhere;
                    }
                }
                """;
        AnalysisResult result = result("External.java", source);
        assertThat(result.limitations()).extracting(Limitation::code).contains("UNRESOLVED_CONTEXT");
        assertThat(result.defects()).filteredOn(d -> d.ruleId().equals("VAR-02")).singleElement()
                .satisfies(d -> assertThat(d.description()).contains("nowhere").doesNotContain("Missing"));
    }

    @Test
    @DisplayName("TC-044: 131,072 UTF-8 bytes (multi-byte padding) are analyzed, 131,073 are 413")
    void byteLimitBoundary() throws Exception {
        assertThat(result("A.java", sized(MAX_BYTES)).status()).isEqualTo(AnalysisStatus.COMPLETE);
        assertError(analyze("A.java", sized(MAX_BYTES + 1)), 413, "SOURCE_TOO_LARGE");
    }

    @DisplayName("TC-045: 5,000 lines are analyzed and 5,001 are 413, for LF, CRLF and CR")
    @ParameterizedTest(name = "{0}")
    @ValueSource(strings = {"LF", "CRLF", "CR"})
    void lineLimitBoundary(String name) throws Exception {
        String eol = Map.of("LF", "\n", "CRLF", "\r\n", "CR", "\r").get(name);
        assertThat(result("A.java", lines(MAX_LINES, eol, true)).status()).isEqualTo(AnalysisStatus.COMPLETE);
        assertThat(result("A.java", lines(MAX_LINES, eol, false)).status()).isEqualTo(AnalysisStatus.COMPLETE);
        assertError(analyze("A.java", lines(MAX_LINES + 1, eol, true)), 413, "SOURCE_TOO_LARGE");
    }

    @DisplayName("TC-046: invalid file names are 400 and never become files")
    @ParameterizedTest(name = "[{index}] \"{0}\"")
    @ValueSource(strings = {"A.txt", "A", "../A.java", "dir/A.java", "C:\\A.java", "1A.java", "A .java", ""})
    void invalidFileName(String fileName) throws Exception {
        assertError(analyze(fileName, "class A {}"), 400, "INVALID_REQUEST");
        try (Stream<Path> files = Files.walk(dir)) {
            assertThat(files.map(f -> f.getFileName().toString())).doesNotContain("A.java", "A.txt");
        }
    }

    @Test
    @DisplayName("TC-046: empty, blank, malformed and extra-field requests are 400")
    void invalidBodies() throws Exception {
        assertError(analyze("A.java", ""), 400, "INVALID_REQUEST");
        assertError(analyze("A.java", "  \n\t"), 400, "INVALID_REQUEST");
        assertError(send("{\"fileName\":\"A.java\",\"sourceCode\":"), 400, "INVALID_REQUEST");
        assertError(send("{\"fileName\":\"A.java\",\"sourceCode\":\"class A {}\",\"path\":\"/etc\"}"), 400, "INVALID_REQUEST");
    }

    @Test
    @DisplayName("FR-040: re-analyzing edited code returns a new analysis with the updated findings")
    void reanalysisOfEditedCode() throws Exception {
        AnalysisResult before = result("A.java", "class A { void m() { int unused = 1; } }");
        AnalysisResult after = result("A.java", "class A { void m() { } }");
        assertThat(findings(before)).containsExactly("VAR-01@1");
        assertThat(after.defects()).isEmpty();
        assertThat(after.analysisId()).isNotEqualTo(before.analysisId());
    }

    /** "class A {}" plus a comment padded with two-byte characters to exactly {@code bytes} UTF-8 bytes. */
    private static String sized(int bytes) {
        String head = "class A {}\n//";
        int pad = bytes - head.getBytes(StandardCharsets.UTF_8).length;
        String source = head + "é".repeat(pad / 2) + "x".repeat(pad % 2);
        assertThat(source.getBytes(StandardCharsets.UTF_8)).hasSize(bytes);
        return source;
    }

    private static String lines(int count, String eol, boolean trailing) {
        return "class A {}" + eol + ("//" + eol).repeat(count - 2) + "//" + (trailing ? eol : "");
    }

    private static List<String> findings(AnalysisResult result) {
        return result.defects().stream().map(d -> d.ruleId() + "@" + d.location().startLine()).sorted().toList();
    }

    private static Map<String, RuleExecutionStatus> statuses(AnalysisResult result) {
        return result.ruleStatuses().stream().collect(Collectors.toMap(RuleStatus::ruleId, RuleStatus::status));
    }

    private static void assertError(HttpResponse<String> response, int status, String code) throws Exception {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        assertThat(JSON.readTree(response.body()).get("code").asText()).isEqualTo(code);
    }

    private AnalysisResult result(String fileName, String source) throws Exception {
        HttpResponse<String> response = analyze(fileName, source);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return JSON.readValue(response.body(), AnalysisResult.class);
    }

    private HttpResponse<String> analyze(String fileName, String source) throws Exception {
        return send(JSON.writeValueAsString(new AnalysisRequest(fileName, source)));
    }

    private HttpResponse<String> send(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/analyses"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
