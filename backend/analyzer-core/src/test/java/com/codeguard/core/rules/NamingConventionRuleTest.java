package com.codeguard.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.ast.SharedAnalysisContext;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class NamingConventionRuleTest {
    private final NamingConventionRule rule = new NamingConventionRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    @Test
    void identityMatchesFrozenCatalog() {
        assertEquals("QUAL-03", rule.id());
        assertEquals(Category.QUALITY, rule.category());
        assertTrue(RuleCatalog.V1.stream().anyMatch(info -> info.id().equals(rule.id())));
    }

    @Test
    void acceptsSupportedConventions() {
        String source = """
                class HTTPServer2 {
                    static final int MAX_RETRIES_2 = 2;
                    void sendRequest() { int retryCount2 = 0; }
                }
                """;
        assertEquals(List.of(), analyze(source));
    }

    @Test
    void reportsClassesMethodsLocalsAndConstantsInSourceOrder() {
        String source = """
                class bad_class {
                    static final int maxRetries = 2;
                    void Send_Request() {
                        int Retry_Count = 0;
                    }
                }
                """;
        List<Defect> defects = analyze(source);
        assertEquals(List.of(1, 2, 3, 4), defects.stream().map(d -> d.location().startLine()).toList());
        assertTrue(defects.get(0).description().contains("PascalCase"));
        assertTrue(defects.get(1).description().contains("UPPER_SNAKE_CASE"));
        assertTrue(defects.get(2).description().contains("camelCase"));
        assertTrue(defects.get(3).suggestedFix().contains("Rename"));
        assertEquals(7, defects.get(0).location().startColumn());
        assertEquals(16, defects.get(0).location().endColumn());
        assertEquals(22, defects.get(1).location().startColumn());
        assertEquals(32, defects.get(1).location().endColumn());
        defects.forEach(defect -> {
            assertEquals(Severity.LOW, defect.severity());
            assertEquals(Confidence.DEFINITE, defect.confidence());
            assertNotNull(defect.location());
        });
    }

    @Test
    void constructorsOverridesAndUnsupportedDeclarationsAreExempt() {
        String source = """
                interface bad_interface { void goodContract(); }
                record bad_record(int BadComponent) {}
                enum bad_enum { bad_value }
                class GoodClass {
                    int BadField;
                    GoodClass(int BadParameter) {}
                    @java.lang.Override public String ToString() { return "x"; }
                }
                """;
        assertEquals(List.of(), analyze(source));
    }

    @Test
    void sampleIsSyntheticAndDetected() throws Exception {
        String source = Files.readString(Path.of("../../samples/maintainability/PoorNaming.java"), StandardCharsets.UTF_8);
        assertEquals(4, analyze(source).size());
    }

    @Test
    void malformedInputSkipsWithoutUsingRecoveredAst() {
        RuleSkippedException error = assertThrows(RuleSkippedException.class,
                () -> analyze("class broken_name { void Bad( { int Bad_Local = 1; }"));
        assertTrue(error.getMessage().contains("parsed"));
    }

    @Test
    void resultIsDeterministic() {
        String source = "class bad_name { static final int bad = 1; void Bad() { int Bad = 0; } }";
        assertEquals(analyze(source), analyze(source));
    }
}
