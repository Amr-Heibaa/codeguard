package com.codeguard.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.codeguard.core.contract.AnalysisRequest;
import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.AnalysisStatus;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleCatalogResponse;
import com.codeguard.core.contract.RuleInfo;
import com.codeguard.core.contract.Summary;
import com.codeguard.core.engine.AnalysisEngine;
import com.codeguard.core.engine.RuleRegistry;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;
import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.NetworkInterface;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs the packaged jar as a user would ({@code java -jar}) with the real worker started from worker/lib. */
class PackagedApiIT {
    private static final Path JAR = Path.of(System.getProperty("api.jar"));
    private static final Path FIXTURES = Path.of("../../docs/architecture/fixtures");
    private static final Path SAMPLES = Path.of("../../samples");
    private static final ObjectMapper JSON = JsonMapper.builder().findAndAddModules().build();
    private static final String SECRET = "SecretSourceMarker";

    @TempDir static Path dir;
    private static Process server;
    private static Path log;
    private static int port;
    private final HttpClient http = HttpClient.newHttpClient();

    @BeforeAll
    static void startServer() throws Exception {
        log = dir.resolve("server.log");
        // Asks for all interfaces on purpose: loopback must win.
        server = java(JAR, log, "--server.port=0", "--server.address=0.0.0.0");
        port = awaitPort(server, log);
    }

    private static int awaitPort(Process server, Path log) throws Exception {
        Pattern started = Pattern.compile("Tomcat started on port (\\d+)");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(60);
        while (true) {
            Matcher m = started.matcher(Files.readString(log));
            if (m.find()) return Integer.parseInt(m.group(1));
            assertThat(server.isAlive() && System.nanoTime() < deadline).as("server start:\n" + Files.readString(log)).isTrue();
            Thread.sleep(100);
        }
    }

    @AfterAll
    static void stopServer() throws Exception {
        if (server != null) server.destroyForcibly().waitFor();
    }

    private static Process java(Path jar, Path output, String... args) throws IOException {
        // One temp directory per server: a killed API may leave an empty worker directory behind.
        Path tmp = Files.createDirectory(Path.of(output + ".tmp"));
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Djava.io.tmpdir=" + tmp, "-jar", jar.toString()));
        command.addAll(List.of(args));
        return new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true).redirectOutput(output.toFile()).start();
    }

    @Test
    void rulesEqualTheFrozenFixture() throws Exception {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/api/v1/rules")).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readTree(response.body())).isEqualTo(JSON.readTree(Files.readString(FIXTURES.resolve("rules.example.json"))));
    }

    /** CG-52 / TC-054: the public catalog, frozen catalog and real worker registry have the same 21 rules. */
    @Test
    void registeredRulesMatchThePublishedCatalogAndFourThresholds() throws Exception {
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/api/v1/rules")).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(200);
        List<RuleInfo> published = JSON.readValue(response.body(), RuleCatalogResponse.class).rules();

        assertThat(published).containsExactlyElementsOf(RuleCatalog.V1);
        assertThat(published).extracting(RuleInfo::id).containsExactly(
                "SYN-01", "SYN-02", "SYN-03",
                "VAR-01", "VAR-02", "VAR-03", "VAR-04", "VAR-05",
                "LOG-01", "LOG-02", "LOG-03", "LOG-04", "LOG-05", "LOG-06", "LOG-07",
                "QUAL-01", "QUAL-02", "QUAL-03", "QUAL-04", "QUAL-05", "QUAL-06");
        Map<String, String> thresholds = published.stream().filter(rule -> rule.threshold() != null)
                .collect(Collectors.toMap(RuleInfo::id, RuleInfo::threshold, (left, right) -> left, LinkedHashMap::new));
        assertThat(thresholds).hasSize(4)
                .containsEntry("QUAL-01", ">= 30 tokens")
                .containsEntry("QUAL-04", "> 3 levels")
                .containsEntry("QUAL-05", "> 50 lines")
                .containsEntry("QUAL-06", "> 5 parameters");

        AnalysisResult actual = result("class CatalogProbe {}");
        assertThat(actual.ruleStatuses()).extracting(status -> status.ruleId())
                .containsExactlyElementsOf(published.stream().map(RuleInfo::id).toList());
        assertThat(actual.ruleStatuses()).allMatch(status -> status.status().name().equals("EXECUTED"));
    }

    @Test
    void realAnalysisReturnsAContractResultWithFindings() throws Exception {
        HttpResponse<String> response = analyze("A.java", "class A {\n    void m() {\n        int unused;\n        int y = \"text\";\n    }\n}\n");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type")).contains("application/json");
        AnalysisResult result = JSON.readValue(response.body(), AnalysisResult.class);
        assertThat(result.fileName()).isEqualTo("A.java");
        assertThat(result.ruleStatuses()).hasSameSizeAs(RuleCatalog.V1);
        assertThat(result.defects()).extracting(d -> d.ruleId()).contains("VAR-01", "VAR-04");
        assertThat(result.summary()).isEqualTo(Summary.of(result.defects()));

        // Same JSON shape as the shared fixture the frontend is built on.
        JsonNode actual = JSON.readTree(response.body());
        JsonNode fixture = JSON.readTree(Files.readString(FIXTURES.resolve("partial.example.json")));
        assertThat(actual.fieldNames()).toIterable().containsExactlyElementsOf(() -> fixture.fieldNames());
        assertThat(actual.at("/defects/0").fieldNames()).toIterable().containsExactlyElementsOf(() -> fixture.at("/defects/0").fieldNames());
        assertThat(actual.get("analyzedAt").isTextual()).isTrue();
    }

    /** CG-19: every sample through real REST + worker matches the in-process engine, and together they hit all 21 rules. */
    @Test
    void everySampleMatchesTheEngineAndAllTwentyOneRulesFire() throws Exception {
        AnalysisEngine engine = new AnalysisEngine(RuleRegistry.standard());
        Set<String> fired = new TreeSet<>();
        try (Stream<Path> files = Files.walk(SAMPLES)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).sorted().toList()) {
                String name = file.getFileName().toString();
                String source = Files.readString(file);
                HttpResponse<String> response = analyze(name, source);
                assertThat(response.statusCode()).as(name).isEqualTo(200);
                AnalysisResult rest = JSON.readValue(response.body(), AnalysisResult.class);
                AnalysisResult local = engine.analyze(rest.analysisId(), name, source);
                assertThat(rest.status()).as(name).isEqualTo(local.status());
                assertThat(rest.ruleStatuses()).as(name).isEqualTo(local.ruleStatuses());
                assertThat(findings(rest)).as(name).isEqualTo(findings(local));
                assertThat(rest.summary()).as(name).isEqualTo(Summary.of(rest.defects()));
                assertThat(rest.summary().totalDefects()).as(name).isEqualTo(rest.defects().size());
                assertThat(rest.defects()).as(name + " dedup").extracting(d -> d.ruleId() + "@" + d.location()).doesNotHaveDuplicates();
                if (file.getParent().endsWith("valid")) assertThat(rest.defects()).as(name).isEmpty();
                rest.defects().forEach(d -> fired.add(d.ruleId()));
            }
        }
        assertThat(fired).containsExactlyInAnyOrderElementsOf(RuleCatalog.V1.stream().map(RuleInfo::id).toList());
    }

    /** COMPLETE, PARTIAL and FAILED through the real worker; README "Limits": very deep nesting fails both stages. */
    @Test
    void overallStatusesAndSizeLimitEndToEnd() throws Exception {
        assertThat(result("class A {}").status()).isEqualTo(AnalysisStatus.COMPLETE);
        AnalysisResult partial = result("class A { int x = 1 }");
        assertThat(partial.status()).isEqualTo(AnalysisStatus.PARTIAL);
        assertThat(partial.limitations()).extracting(Limitation::code).contains("SEMANTIC_ANALYSIS_SKIPPED", "RULES_SKIPPED");
        AnalysisResult failed = result("class A { int x = " + "(".repeat(20_000) + "1" + ")".repeat(20_000) + "; }");
        assertThat(failed.status()).isEqualTo(AnalysisStatus.FAILED);
        assertThat(failed.defects()).isEmpty();
        assertThat(failed.summary().totalDefects()).isZero();
        HttpResponse<String> tooLong = analyze("A.java", "x\n".repeat(5_001));
        assertThat(tooLong.statusCode()).isEqualTo(413);
        assertThat(JSON.readTree(tooLong.body()).get("code").asText()).isEqualTo("SOURCE_TOO_LARGE");
    }

    private AnalysisResult result(String source) throws Exception {
        return result("A.java", source);
    }

    private AnalysisResult result(String fileName, String source) throws Exception {
        HttpResponse<String> response = analyze(fileName, source);
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return JSON.readValue(response.body(), AnalysisResult.class);
    }

    @Test
    void missingDependencyIsALimitationNotADefect() throws Exception {
        AnalysisResult result = JSON.readValue(analyze("A.java",
                "import org.missing.Util;\n\nclass A {\n    int m() {\n        int n = 5 / 0;\n        return Util.count() + n;\n    }\n}\n").body(), AnalysisResult.class);
        assertThat(result.limitations()).extracting(Limitation::code).contains("UNRESOLVED_CONTEXT");
        assertThat(result.defects()).extracting(Defect::ruleId).contains("LOG-07").doesNotContain("VAR-02", "VAR-04");
    }

    @Test
    void mixedSourceReportsEveryCategory() throws Exception {
        String source = "class bad_name {\n    void m(int a) {\n        int unused = 1;\n        if (a > 1) {\n        }\n"
                + "        int z = a / 0;\n        System.out.println(z + undefined);\n    }\n}\n";
        AnalysisResult result = JSON.readValue(analyze("bad_name.java", source).body(), AnalysisResult.class);
        assertThat(result.defects()).extracting(Defect::category).contains(Category.VARIABLE, Category.LOGIC, Category.QUALITY);
        assertThat(result.defects()).extracting(Defect::ruleId).contains("VAR-01", "VAR-02", "LOG-03", "LOG-07", "QUAL-03");
        assertThat(result.ruleStatuses()).hasSameSizeAs(RuleCatalog.V1);
    }

    /** CG-52 / TC-031..036: positive and negative QUAL-01..03 cases through HTTP and the real worker. */
    @Test
    void duplicateDocumentationAndNamingCasesRunThroughTheRealApi() throws Exception {
        assertRule("QUAL-01", result("DuplicateBoundary.java", duplicateSource(30)), true);
        assertRule("QUAL-01", result("DuplicateBoundary.java", duplicateSource(29)), false);

        assertRule("QUAL-02", result("MissingDocs.java", "public class MissingDocs { public void run() {} }"), true);
        assertRule("QUAL-02", result("Documented.java", "/** Type docs. */ public class Documented { /** Method docs. */ public void run() {} }"), false);

        assertRule("QUAL-03", result("bad_name.java", "class bad_name { void BadMethod() { int BadVariable = 0; } }"), true);
        assertRule("QUAL-03", result("GoodName.java", "class GoodName { void goodMethod() { int goodVariable = 0; } }"), false);
    }

    /** CG-52 / TC-037..042 and TC-057..060: D-047/D-059 boundaries through REST. */
    @Test
    void maintainabilityThresholdBoundariesRunThroughTheRealApi() throws Exception {
        assertRule("QUAL-01", result("DuplicateBoundary.java", duplicateSource(29)), false);
        assertRule("QUAL-01", result("DuplicateBoundary.java", duplicateSource(30)), true);

        assertRule("QUAL-05", result("MethodBoundary.java", methodLines(50)), false);
        assertRule("QUAL-05", result("MethodBoundary.java", methodLines(51)), true);

        assertRule("QUAL-06", result("ParameterBoundary.java", parameters(5)), false);
        assertRule("QUAL-06", result("ParameterBoundary.java", parameters(6)), true);

        assertRule("QUAL-04", result("NestingBoundary.java", nesting(3)), false);
        assertRule("QUAL-04", result("NestingBoundary.java", nesting(4)), true);
    }

    private static void assertRule(String ruleId, AnalysisResult result, boolean expected) {
        assertThat(result.ruleStatuses()).filteredOn(status -> status.ruleId().equals(ruleId))
                .singleElement().matches(status -> status.status().name().equals("EXECUTED"));
        if (expected) assertThat(result.defects()).extracting(Defect::ruleId).contains(ruleId);
        else assertThat(result.defects()).extracting(Defect::ruleId).doesNotContain(ruleId);
    }

    private static String duplicateSource(int tokens) {
        String block = (tokens % 2 == 1 ? "-" : "") + java.util.stream.IntStream.rangeClosed(1, tokens / 2)
                .mapToObj(i -> i + ",").collect(Collectors.joining());
        return "class DuplicateBoundary { int[] values = {\n" + block + "\n901,\n" + block + "\n902\n}; }";
    }

    private static String methodLines(int count) {
        return "class MethodBoundary { int value; void run() {\n" + "value++;\n".repeat(count) + "} }";
    }

    private static String parameters(int count) {
        String declarations = java.util.stream.IntStream.range(0, count).mapToObj(i -> "int p" + i).collect(Collectors.joining(", "));
        return "class ParameterBoundary { void run(" + declarations + ") {} }";
    }

    private static String nesting(int depth) {
        return "class NestingBoundary { int value; void run() { " + "if (value > 0) { ".repeat(depth)
                + "value++;" + " }".repeat(depth) + " } }";
    }

    private static Set<String> findings(AnalysisResult result) {
        return result.defects().stream().map(d -> d.ruleId() + "@" + (d.location() == null ? "?" : d.location().startLine()))
                .collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    void syntaxErrorIsA200Finding() throws Exception {
        HttpResponse<String> response = analyze("A.java", "class A { int x = 1 }");
        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(JSON.readValue(response.body(), AnalysisResult.class).defects()).extracting(d -> d.ruleId()).contains("SYN-01");
    }

    @Test
    void parallelRequestsAreBusyAndTheServerRecovers() throws Exception {
        HttpRequest request = analysis(port, "A.java", "class A {}");
        List<CompletableFuture<HttpResponse<String>>> calls = Stream.generate(
                () -> http.sendAsync(request, HttpResponse.BodyHandlers.ofString())).limit(4).toList();
        List<Integer> statuses = calls.stream().map(c -> c.join().statusCode()).toList();
        assertThat(statuses).contains(200, 429).containsOnly(200, 429);
        assertThat(analyze("A.java", "class A {}").statusCode()).isEqualTo(200);
    }

    @Test
    void killedWorkerIs500AndTheNextAnalysisWorks() throws Exception {
        CompletableFuture<HttpResponse<String>> call = http.sendAsync(analysis(port, "A.java", "class A {}"), HttpResponse.BodyHandlers.ofString());
        assertThat(awaitWorker(server).destroyForcibly()).isTrue();
        HttpResponse<String> response = call.get(15, TimeUnit.SECONDS);
        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(JSON.readTree(response.body()).get("code").asText()).isEqualTo("INTERNAL_ERROR");
        assertThat(workers(server)).isEmpty();
        assertThat(analyze("A.java", "class A {}").statusCode()).isEqualTo(200);
    }

    /** Known limitation (README "If the API process dies"): the worker outlives the API, but a normal analysis ends by itself. */
    @Test
    void workerOfAKilledApiFinishesOnItsOwn() throws Exception {
        Path output = dir.resolve("crash.log");
        Process api = java(JAR, output, "--server.port=0");
        try {
            http.sendAsync(analysis(awaitPort(api, output), "A.java", "class A {}"), HttpResponse.BodyHandlers.ofString());
            ProcessHandle worker = awaitWorker(api);
            api.destroyForcibly().waitFor();
            worker.onExit().get(30, TimeUnit.SECONDS);
        } finally {
            api.destroyForcibly().waitFor();
        }
    }

    /** Windows also lists a conhost.exe child, so match the executable. */
    private static Stream<ProcessHandle> workers(Process api) {
        return api.children().filter(c -> c.isAlive() && c.info().command().filter(x -> x.matches(".*[/\\\\]java(\\.exe)?")).isPresent());
    }

    private static ProcessHandle awaitWorker(Process api) throws Exception {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
        while (System.nanoTime() < deadline) {
            Optional<ProcessHandle> worker = workers(api).findFirst();
            if (worker.isPresent()) return worker.get();
            Thread.sleep(5);
        }
        throw new AssertionError("No worker process started");
    }

    private static HttpRequest analysis(int port, String fileName, String source) throws Exception {
        return HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/analyses")).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(new AnalysisRequest(fileName, source)))).build();
    }

    @Test
    void listensOnLoopbackOnly() throws Exception {
        List<InetAddress> external = NetworkInterface.networkInterfaces().flatMap(NetworkInterface::inetAddresses)
                .filter(a -> !a.isLoopbackAddress() && a instanceof Inet4Address).toList();
        for (InetAddress address : external) {
            assertThatThrownBy(() -> {
                try (Socket socket = new Socket()) {
                    socket.connect(new InetSocketAddress(address, port), 2_000);
                }
            }).as(address.toString()).isInstanceOf(IOException.class);
        }
    }

    @Test
    void sourceIsNeitherLoggedNorLeftOnDisk() throws Exception {
        assertThat(analyze("A.java", "class A { String s = \"" + SECRET + "\"; }").statusCode()).isEqualTo(200);
        assertThat(send("{\"sourceCode\":" + SECRET + "}").statusCode()).isEqualTo(400);
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                assertThat(Files.readString(file, StandardCharsets.ISO_8859_1)).as(file.toString()).doesNotContain(SECRET);
            }
        }
        try (Stream<Path> files = Files.list(Path.of(log + ".tmp"))) {
            assertThat(files.filter(f -> f.getFileName().toString().startsWith("codeguard-worker-"))).isEmpty();
        }
    }

    @Test
    void refusesToStartWithoutWorkerLibraries() throws Exception {
        Path alone = Files.copy(JAR, Files.createDirectory(dir.resolve("alone")).resolve("api.jar"));
        Path output = dir.resolve("alone.log");
        Process process = java(alone, output, "--server.port=0");
        try {
            assertThat(process.waitFor(60, TimeUnit.SECONDS)).isTrue();
            assertThat(process.exitValue()).isNotZero();
            assertThat(Files.readString(output)).contains("Missing worker libraries");
        } finally {
            process.destroyForcibly().waitFor();
        }
    }

    private HttpResponse<String> analyze(String fileName, String source) throws Exception {
        return http.send(analysis(port, fileName, source), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> send(String body) throws Exception {
        return http.send(HttpRequest.newBuilder(uri("/api/v1/analyses")).header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    private static URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }
}
