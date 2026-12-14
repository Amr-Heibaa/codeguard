package com.codeguard.core.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.codeguard.core.contract.Limitation;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** The published diagnostic fixture must equal real analyzer output, so downstream rules can rely on it. */
class CompilerFixtureTest {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Path FIXTURE = Path.of("../../docs/architecture/fixtures/compiler-diagnostics.example.json");

    @Test
    void fixtureMatchesAnalyzerOutput() throws IOException {
        for (JsonNode c : JSON.readTree(FIXTURE.toFile()).get("cases")) {
            var out = CompilerAnalyzer.analyze(c.get("fileName").asText(), c.get("sourceCode").asText());
            ArrayNode diagnostics = JSON.createArrayNode();
            out.diagnostics().forEach(d -> {
                ObjectNode n = diagnostics.addObject();
                n.put("code", d.code());
                n.put("kind", d.kind().name());
                n.put("ruleId", DiagnosticOwnership.ownerOf(d.code()).orElse(null));
                n.set("location", JSON.valueToTree(d.location()));
            });
            ArrayNode limitations = JSON.createArrayNode();
            out.limitations().stream().map(Limitation::code).forEach(limitations::add);
            String name = c.get("name").asText();
            assertEquals(c.get("diagnostics"), diagnostics, name);
            assertEquals(c.get("limitations"), limitations, name);
        }
    }
}
