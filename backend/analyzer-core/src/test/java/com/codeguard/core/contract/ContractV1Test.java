package com.codeguard.core.contract;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Verifies the Java records against the shared v1 fixtures that the TypeScript tests also read. */
class ContractV1Test {
    private static final Path FIXTURES = Path.of("../../docs/architecture/fixtures");
    private static final ObjectMapper JSON = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
            .enable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES)
            .enable(DeserializationFeature.FAIL_ON_MISSING_CREATOR_PROPERTIES);

    private static JsonNode fixture(String name) throws IOException {
        return JSON.readTree(Files.readString(FIXTURES.resolve(name)));
    }

    /** Fixture -> record -> JSON must be identical: no missing, extra or renamed fields. */
    private static <T> T roundTrip(String name, Class<T> type) throws IOException {
        JsonNode expected = fixture(name);
        T value = JSON.treeToValue(expected, type);
        assertEquals(expected, JSON.readTree(JSON.writeValueAsString(value)), name);
        return value;
    }

    @ParameterizedTest
    @ValueSource(strings = {"complete.example.json", "partial.example.json", "failed.example.json"})
    void resultFixturesRoundTripAndReconcile(String name) throws IOException {
        AnalysisResult result = roundTrip(name, AnalysisResult.class);
        assertEquals(Summary.of(result.defects()), result.summary(), "summary reconciles with defects");
        assertEquals(AnalysisStatus.from(result.ruleStatuses()), result.status(), "status follows rule statuses");
        assertEquals(ids(), result.ruleStatuses().stream().map(RuleStatus::ruleId).toList(), "one status per rule, catalog order");
        if (result.status() != AnalysisStatus.COMPLETE) assertTrue(!result.limitations().isEmpty(), "incomplete result discloses limitations");
    }

    @Test
    void otherFixturesRoundTrip() throws IOException {
        roundTrip("request.example.json", AnalysisRequest.class);
        roundTrip("error.example.json", ErrorResponse.class);
        roundTrip("worker-request.example.json", WorkerRequest.class);
        WorkerResponse worker = roundTrip("worker-response.example.json", WorkerResponse.class);
        assertEquals(WorkerRequest.PROTOCOL_VERSION, worker.protocolVersion());
    }

    @Test
    void catalogMatchesRulesFixtureAndCoversChecklist() throws IOException {
        RuleCatalogResponse rules = roundTrip("rules.example.json", RuleCatalogResponse.class);
        assertEquals(RuleCatalog.V1, rules.rules());
        assertEquals(21, new HashSet<>(ids()).size(), "21 unique rule IDs");
        assertEquals(22, RuleCatalog.V1.stream().mapToInt(RuleInfo::checklistEntries).sum(), "22 checklist entries");
    }

    @Test
    void enumsMatchSharedFixture() throws IOException {
        JsonNode e = fixture("enums.json");
        assertEquals(names(e, "severity"), names(Severity.values()));
        assertEquals(names(e, "confidence"), names(Confidence.values()));
        assertEquals(names(e, "category"), names(Category.values()));
        assertEquals(names(e, "analysisStatus"), names(AnalysisStatus.values()));
        assertEquals(names(e, "ruleExecutionStatus"), names(RuleExecutionStatus.values()));
        assertEquals(names(e, "errorCode"), List.of(ErrorResponse.INVALID_REQUEST, ErrorResponse.SOURCE_TOO_LARGE,
                ErrorResponse.ANALYZER_BUSY, ErrorResponse.INTERNAL_ERROR, ErrorResponse.ANALYSIS_TIMEOUT));
        assertEquals(names(e, "ruleId"), ids());
    }

    @Test
    void invalidEnumValueIsRejected() {
        String bad = "{\"ruleId\":\"SYN-01\",\"status\":\"DONE\",\"reason\":null}";
        assertThrows(IOException.class, () -> JSON.readValue(bad, RuleStatus.class));
    }

    @Test
    void locationsAreOneBasedAndOrdered() {
        new SourceLocation(1, 1, 1, 1); // empty range at file start is valid
        assertThrows(IllegalArgumentException.class, () -> new SourceLocation(0, 1, 1, 2));
        assertThrows(IllegalArgumentException.class, () -> new SourceLocation(2, 1, 1, 5));
        assertThrows(IllegalArgumentException.class, () -> new SourceLocation(1, 5, 1, 4));
    }

    @Test
    void completeFixtureLocationIsUtf16AndEndExclusive() throws IOException {
        AnalysisRequest request = JSON.treeToValue(fixture("request.example.json"), AnalysisRequest.class);
        AnalysisResult result = JSON.treeToValue(fixture("complete.example.json"), AnalysisResult.class);
        SourceLocation loc = result.defects().get(0).location();
        String line = request.sourceCode().lines().toList().get(loc.startLine() - 1);
        assertEquals("10 / 0", line.substring(loc.startColumn() - 1, loc.endColumn() - 1));
    }

    @Test
    void ruleStatusReasonOnlyWhenNotExecuted() {
        assertNull(new RuleStatus("SYN-01", RuleExecutionStatus.EXECUTED, null).reason());
        assertThrows(IllegalArgumentException.class, () -> new RuleStatus("SYN-01", RuleExecutionStatus.EXECUTED, "x"));
        assertThrows(IllegalArgumentException.class, () -> new RuleStatus("SYN-01", RuleExecutionStatus.SKIPPED, null));
    }

    @Test
    void validRequestPasses() throws IOException {
        AnalysisRequest request = JSON.treeToValue(fixture("request.example.json"), AnalysisRequest.class);
        assertTrue(RequestValidator.validate(request).isEmpty());
    }

    @Test
    void invalidRequestFixturesYieldExpectedErrors() throws IOException {
        for (JsonNode c : fixture("request.invalid.json")) {
            AnalysisRequest request = JSON.treeToValue(c.get("request"), AnalysisRequest.class);
            assertEquals(c.get("expectedCode").asText(),
                    RequestValidator.validate(request).map(ErrorResponse::code).orElse("VALID"), c.get("case").asText());
        }
    }

    @Test
    void sizeAndLineBoundaries() {
        String atBytes = "a".repeat(RequestValidator.MAX_SOURCE_BYTES);
        assertTrue(RequestValidator.validate(new AnalysisRequest("A.java", atBytes)).isEmpty());
        assertEquals(ErrorResponse.SOURCE_TOO_LARGE, RequestValidator.validate(new AnalysisRequest("A.java", atBytes + "a")).orElseThrow().code());
        // multi-byte characters count as UTF-8 bytes, not chars: 65,537 x 2 bytes > 128 KiB
        assertEquals(ErrorResponse.SOURCE_TOO_LARGE, RequestValidator.validate(new AnalysisRequest("A.java", "é".repeat(65_537))).orElseThrow().code());

        String atLines = "x\n".repeat(RequestValidator.MAX_SOURCE_LINES); // trailing newline does not add a line
        assertTrue(RequestValidator.validate(new AnalysisRequest("A.java", atLines)).isEmpty());
        assertEquals(ErrorResponse.SOURCE_TOO_LARGE, RequestValidator.validate(new AnalysisRequest("A.java", atLines + "x")).orElseThrow().code());
    }

    @Test
    void lineCountingConventions() {
        assertEquals(1, RequestValidator.countLines("a"));
        assertEquals(1, RequestValidator.countLines("a\n"));
        assertEquals(1, RequestValidator.countLines("a\r\n"));
        assertEquals(2, RequestValidator.countLines("a\r\nb"));
        assertEquals(3, RequestValidator.countLines("a\rb\nc"));
        assertEquals(2, RequestValidator.countLines("a\n\n"));
    }

    @Test
    void ruleSkipAndFailureMapToStatuses() {
        AnalysisRule skipping = new AnalysisRule() {
            public String id() { return "VAR-05"; }
            public Category category() { return Category.VARIABLE; }
            public List<Defect> analyze(AnalysisContext context) { throw new RuleSkippedException("External type unavailable"); }
        };
        RuleSkippedException e = assertThrows(RuleSkippedException.class, () -> skipping.analyze(null));
        assertEquals("External type unavailable", e.getMessage());
        assertEquals(AnalysisStatus.PARTIAL, AnalysisStatus.from(List.of(
                new RuleStatus("SYN-01", RuleExecutionStatus.EXECUTED, null),
                new RuleStatus("VAR-05", RuleExecutionStatus.SKIPPED, e.getMessage()))));
        assertEquals(AnalysisStatus.FAILED, AnalysisStatus.from(List.of(
                new RuleStatus("SYN-01", RuleExecutionStatus.FAILED, "boom"))));
    }

    private static List<String> ids() {
        return RuleCatalog.V1.stream().map(RuleInfo::id).toList();
    }

    private static List<String> names(JsonNode e, String field) {
        return JSON.convertValue(e.get(field), JSON.getTypeFactory().constructCollectionType(List.class, String.class));
    }

    private static List<String> names(Enum<?>[] values) {
        return Arrays.stream(values).map(Enum::name).toList();
    }
}
