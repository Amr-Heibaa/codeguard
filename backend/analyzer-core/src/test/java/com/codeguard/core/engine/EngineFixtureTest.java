package com.codeguard.core.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.codeguard.core.compiler.SyntaxRules;
import com.codeguard.core.compiler.VariableRules;
import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.rules.UnusedVariableRule;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/** The published sample responses must equal real engine output. */
class EngineFixtureTest {
    static final Path FIXTURE = Path.of("../../docs/architecture/fixtures/engine-results.example.json");
    static final ObjectMapper JSON = new ObjectMapper().registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    // Fixed to the rules merged with CG-18, so adding a rule to standard() does not change the sample.
    private static final AnalysisEngine ENGINE = new AnalysisEngine(new RuleRegistry(Stream.of(
            SyntaxRules.all(), VariableRules.all(), List.<AnalysisRule>of(new UnusedVariableRule()))
            .flatMap(List::stream).toList()));

    @Test
    void fixtureMatchesEngineOutput() throws IOException {
        for (JsonNode c : JSON.readTree(FIXTURE.toFile()).get("cases")) {
            assertEquals(c.get("result"), result(c), c.get("name").asText());
        }
    }

    /** Engine output with the three per-run fields (ID, time, duration) fixed. */
    static JsonNode result(JsonNode c) {
        AnalysisResult r = ENGINE.analyze(UUID.fromString("00000000-0000-4000-8000-000000000001"),
                c.get("fileName").asText(), c.get("sourceCode").asText());
        // Through text so numbers compare as parsed JSON.
        try {
            return JSON.readTree(JSON.writeValueAsString(new AnalysisResult(r.analysisId(), r.fileName(), r.status(),
                    Instant.parse("2026-12-15T00:00:00Z"), 0, r.summary(), r.defects(), r.limitations(), r.ruleStatuses())));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }
}
