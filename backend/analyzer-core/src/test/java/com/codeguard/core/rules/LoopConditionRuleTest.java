package com.codeguard.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.ast.SharedAnalysisContext;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.codeguard.core.contract.SourceLocation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class LoopConditionRuleTest {
    private final LoopConditionRule rule = new LoopConditionRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    private List<Defect> inMethod(String body) {
        return analyze("class A { int field; java.util.List<String> list; void run(int n, double d, int[] a) { int x = 0; "
                + body + " } }");
    }

    @Test
    void decreasingCounterWithUpperBoundIsReportedAtTheCondition() {
        Defect defect = analyze("""
                class A {
                  void run(int n) {
                    for (int i = 0; i < n; i--) {
                    }
                  }
                }
                """).get(0);
        assertEquals("LOG-06", defect.ruleId());
        assertEquals(Category.LOGIC, defect.category());
        assertEquals(Severity.HIGH, defect.severity());
        assertEquals(Confidence.POTENTIAL, defect.confidence());
        assertEquals("Loop counter 'i' moves away from its bound", defect.title());
        assertEquals(new SourceLocation(3, 21, 3, 26), defect.location());
        assertTrue(defect.suggestedFix().contains("i++"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"for (int i = 0; i < n; i--) {}", "for (int i = 0; i <= n; --i) {}", "for (int i = n; i >= 0; i++) {}",
        "for (int i = n; i > 0; ++i) {}", "for (int i = 0; n > i; i--) {}", "for (int i = n; 0 <= i; i++) {}",
        "for (int i = 0; i < n; i -= 2) {}", "for (int i = 0; i < n; i += -1) {}", "for (int i = n; i > 0; i = i + 1) {}",
        "for (int i = n; i > 0; i = 1 + i) {}", "for (int i = 0; i < n; i = i - 1) {}", "for (int i = 0; i < list.size(); i--) {}",
        "for (double v = 0; v < d; v -= 0.5) {}", "for (char c = 'a'; c <= 'z'; c--) {}", "for (long i = 0; i < n; i -= 1L) {}",
        "while (x < n) { x--; }", "do { x--; } while (x <= n);", "int i = n; while (i >= 0) { field++; i++; }"})
    void stepAwayFromTheBoundIsReported(String loop) {
        assertEquals(1, inMethod(loop).size(), loop);
    }

    @ParameterizedTest
    @ValueSource(strings = {"for (int i = 0; i < n; i++) {}", "for (int i = n; i >= 0; i--) {}", "for (int i = 0; i < n; i += 2) {}",
        "for (int i = n; i > 0; i -= 3) {}", "for (int i = 0; n > i; ++i) {}", "for (int i = 0; i < n; i = i + 1) {}",
        "while (x < n) { x++; }", "for (int i = 0; i != n; i--) {}", "for (int i = 1; i < n; i *= 2) {}",
        "for (int i = 0; i < n; i += x) {}", "for (int i = 0; i < n; i--) { i += 2; }", "for (int i = 0; i < n; i--, n -= 2) {}",
        "while (x < n) { if (n > 0) x--; }", "for (int i = 0; i < n; i += 0) {}", "for (int i = 0; field < n; i--) {}",
        "for (int i = 0; a[i] < n; i--) {}", "for (;;) {}", "while (x < n) {}"})
    void correctOrUnsupportedLoopsAreAccepted(String loop) {
        assertEquals(List.of(), inMethod(loop), loop);
    }

    @Test
    void nestedLoopsAreCheckedSeparately() {
        List<Defect> defects = inMethod("for (int i = 0; i < n; i++) { for (int j = 0; j < n; j--) {} for (int k = n; k > 0; k++) {} }");
        assertEquals(List.of("Loop counter 'j' moves away from its bound", "Loop counter 'k' moves away from its bound"),
                defects.stream().map(Defect::title).toList());
    }

    @Test
    void growingCounterWithLowerBoundHasTheMatchingSuggestion() {
        Defect defect = inMethod("for (int i = n; i >= 0; i++) {}").get(0);
        assertTrue(defect.description().contains("stays above its bound"));
        assertTrue(defect.suggestedFix().contains("i--"));
    }

    @Test
    void findingsAreInSourceOrderAndReproducible() {
        String source = "class A { void run(int n) {\nfor (int i = 0; i < n; i--) {}\nfor (int j = n; j > 0; j++) {}\n} }";
        List<Defect> defects = analyze(source);
        assertEquals(List.of(2, 3), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of("LOG-06-1", "LOG-06-2"), defects.stream().map(Defect::id).toList());
        assertEquals(defects, analyze(source));
    }

    @Test
    void sampleIsDetected() throws Exception {
        List<Defect> defects = analyze(Files.readString(Path.of("../../samples/logic/WrongLoopCondition.java")));
        assertEquals(List.of(4, 7), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }

    @Test
    void malformedInputIsSkipped() {
        assertThrows(RuleSkippedException.class, () -> analyze("class A { void run( {"));
    }
}
