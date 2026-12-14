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
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;

class UnusedVariableRuleTest {

    private final UnusedVariableRule rule = new UnusedVariableRule();

    private static String fixture(String name) throws IOException {
        try (InputStream in = UnusedVariableRuleTest.class.getResourceAsStream("/rules/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    /** "name@line" of each finding, in report order. */
    private static List<String> found(List<Defect> defects) {
        return defects.stream().map(d -> d.title().replaceAll(".*'(.*)'.*", "$1") + "@" + d.location().startLine()).toList();
    }

    @Test
    void identityMatchesTheFrozenCatalog() {
        assertEquals("VAR-01", rule.id());
        assertEquals(Category.VARIABLE, rule.category());
        assertTrue(RuleCatalog.V1.stream().anyMatch(r -> r.id().equals(rule.id()) && r.category() == rule.category()));
    }

    @Test
    void reportsUnusedAndWriteOnlyLocalsOnly() throws IOException {
        List<Defect> defects = analyze(fixture("UnusedVariables.java"));

        // unused, written (write-only), second sibling 'inner', for-each 'item', 'unusedIndex', 'b'
        assertEquals(List.of("unused@9", "written@19", "inner@41", "item@61", "unusedIndex@64", "b@76"), found(defects));
    }

    @Test
    void findingShapeFollowsTheContract() throws IOException {
        Defect unused = analyze(fixture("UnusedVariables.java")).get(0);

        assertEquals("VAR-01", unused.ruleId());
        assertEquals(Category.VARIABLE, unused.category());
        assertEquals(Severity.LOW, unused.severity());
        assertEquals(Confidence.DEFINITE, unused.confidence());
        assertEquals("Sample.java", unused.fileName());
        assertNotNull(unused.suggestedFix());
        // Location is the variable name: "        int unused = 5;" -> columns 13..19 (exclusive end)
        assertEquals(9, unused.location().startLine());
        assertEquals(13, unused.location().startColumn());
        assertEquals(19, unused.location().endColumn());
    }

    @Test
    void writeOnlyIsDescribedDifferentlyFromNeverUsed() throws IOException {
        List<Defect> defects = analyze(fixture("UnusedVariables.java"));

        assertTrue(defects.get(0).description().contains("never used"), defects.get(0).description());
        assertTrue(defects.get(1).description().contains("assigned but never read"), defects.get(1).description());
    }

    @Test
    void usedLocalsProduceNoFinding() {
        String source = """
                class Clean {
                    int sum(int a) {
                        int b = a + 1;
                        return b;
                    }
                }
                """;
        assertEquals(List.of(), analyze(source));
    }

    @Test
    void sampleFileIsReported() throws IOException {
        String source = new String(java.nio.file.Files.readAllBytes(
                java.nio.file.Path.of("../../samples/variables/UnusedLocal.java")), StandardCharsets.UTF_8);
        assertEquals(List.of("unused@3"), found(analyze(source)));
    }

    @Test
    void fieldsAndParametersAreNeverClaimed() {
        String source = """
                class Api {
                    public int exposed;
                    private int hidden;
                    void callback(String event, int code) {}
                }
                """;
        assertEquals(List.of(), analyze(source));
    }

    @Test
    void malformedSourceSkipsInsteadOfGuessing() {
        RuleSkippedException skipped = assertThrows(RuleSkippedException.class, () -> analyze("class Broken { void m( { int x = 1; }"));
        assertTrue(skipped.getMessage().toLowerCase().contains("pars"), skipped.getMessage());
    }

    @Test
    void resultIsDeterministic() throws IOException {
        String source = fixture("UnusedVariables.java");
        assertEquals(analyze(source), analyze(source));
    }
}
