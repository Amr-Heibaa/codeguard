package com.codeguard.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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

class InfiniteLoopRuleTest {
    private final InfiniteLoopRule rule = new InfiniteLoopRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    private List<Defect> inMethod(String body) {
        return analyze("class A { int field; boolean running; int run(int n, int[] a) { int x = 0; " + body + " return x; } void work() {} }");
    }

    @Test
    void whileTrueWithoutExitIsDefiniteAtTheKeyword() {
        Defect defect = analyze("""
                class A {
                  void run() {
                    int x = 0;
                    while (true) {
                      x++;
                    }
                  }
                }
                """).get(0);
        assertEquals("LOG-04", defect.ruleId());
        assertEquals(Category.LOGIC, defect.category());
        assertEquals(Severity.HIGH, defect.severity());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertEquals("Infinite 'while' loop", defect.title());
        assertEquals(new SourceLocation(4, 5, 4, 10), defect.location());
    }

    @ParameterizedTest
    @ValueSource(strings = {"while (true) x++;", "while ((true)) { x++; }", "for (;;) x++;", "for (;true;) x++;",
        "do { x++; } while (true);", "for (int i = 0; ; i++) x++;"})
    void alwaysTrueLoopsAreReported(String loop) {
        assertEquals(1, inMethod(loop).size(), loop);
    }

    @Test
    void callsMakeItPotentialBecauseACalledMethodMayThrow() {
        Defect defect = inMethod("while (true) { work(); }").get(0);
        assertEquals(Confidence.POTENTIAL, defect.confidence());
        assertEquals(Confidence.POTENTIAL, inMethod("while (true) { Object o = new Object(); }").get(0).confidence());
    }

    @ParameterizedTest
    @ValueSource(strings = {"while (true) { if (x > 9) break; x++; }", "while (true) { if (x > 9) return x; x++; }",
        "while (true) { if (x > 9) throw new IllegalStateException(); x++; }", "for (;;) { x++; if (x > 9) break; }",
        "outer: while (true) { while (true) { break outer; } }", "outer: while (true) { for (;;) { x++; if (x > 9) break outer; } }",
        "outer: for (int i = 0; i < n; i++) { while (true) { continue outer; } }", "out: { while (true) { break out; } }",
        "while (true) { System.exit(0); }", "x = switch (n) { default -> { while (true) { yield 1; } } };",
        "while (true) { switch (n) { case 1: return x; default: x++; } }"})
    void loopsWithAnExitAreAccepted(String loop) {
        assertEquals(List.of(), inMethod(loop), loop);
    }

    @ParameterizedTest
    @ValueSource(strings = {"while (true) { while (true) { break; } }", "while (true) { for (int i = 0; i < n; i++) { break; } }",
        "while (true) { switch (n) { case 1: break; default: x++; } }", "lbl: while (true) { inner: while (x > 0) { break inner; } }",
        "while (true) { Runnable r = () -> { return; }; }", "while (true) { new Object() { void f() { return; } }; }",
        "while (true) { inner: for (;;) { continue inner; } }"})
    void exitsThatOnlyLeaveAnInnerConstructDoNotCount(String loop) {
        List<Defect> defects = inMethod(loop);
        assertEquals(1, defects.stream().filter(d -> d.location().startColumn() == inMethodColumn(loop)).count(), loop);
    }

    /** Column of the outer loop's keyword in {@link #inMethod}. */
    private static int inMethodColumn(String loop) {
        String prefix = "class A { int field; boolean running; int run(int n, int[] a) { int x = 0; ";
        int keyword = loop.indexOf(':') >= 0 && loop.indexOf(':') < loop.indexOf(' ') + 1 ? loop.indexOf(' ') + 1 : 0;
        return prefix.length() + keyword + 1;
    }

    @Test
    void innerInfiniteLoopIsReportedOnItsOwn() {
        List<Defect> defects = inMethod("for (int i = 0; i < n; i++) { while (true) { x++; } }");
        assertEquals(List.of("Infinite 'while' loop"), defects.stream().map(Defect::title).toList());
    }

    @ParameterizedTest
    @ValueSource(strings = {"while (x < n) { field++; }", "while (n > 0) { x++; }", "for (int i = 0; i < n;) { x++; }",
        "do { field++; } while (x != 5);", "final boolean go = true; while (go) { x++; }", "while (!(x == n)) {}"})
    void conditionThatNeverChangesIsPotential(String loop) {
        Defect defect = inMethod(loop).get(0);
        assertEquals(Confidence.POTENTIAL, defect.confidence(), loop);
        assertEquals(true, defect.description().contains("never ends"), loop);
    }

    @ParameterizedTest
    @ValueSource(strings = {"while (x < n) { x++; }", "while (x < n) x += 2;", "for (int i = 0; i < n; i++) {}",
        "while (n > 0) { n--; }", "do { x = x + 1; } while (x < 10);", "while (x < n) { if (x > 2) break; }",
        "while (x < n) { return x; }", "while (running) { x++; }", "while (field < 3) { x++; }", "while (a[0] > 0) { x++; }",
        "while (x < a.length) { x++; }", "while (check()) { x++; }", "while (x++ < n) {}", "while (false) {}",
        "while (x < n) { x = n; }", "for (int v : a) { x++; }"})
    void loopsThatCanEndOrAreNotAnalysedAreAccepted(String loop) {
        assertEquals(List.of(), analyze("class A { int field; boolean running; boolean check() { return false; } "
                + "int run(int n, int[] a) { int x = 0; " + loop + " return x; } }"), loop);
    }

    @Test
    void shadowedNameIsResolvedByScope() {
        assertEquals(1, analyze("class A { int x; void run(int n) { int i = 0; while (i < n) { x++; } } }").size());
        assertEquals(List.of(), analyze("class A { void run(int n) { int i = 0; while (i < n) { i++; } } }"));
    }

    @Test
    void findingsAreInSourceOrderAndReproducible() {
        String source = "class A { void run() {\nwhile (true) {}\nfor (;;) {}\ndo {} while (true);\n} }";
        List<Defect> defects = analyze(source);
        assertEquals(List.of(2, 3, 4), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of("LOG-04-1", "LOG-04-2", "LOG-04-3"), defects.stream().map(Defect::id).toList());
        assertEquals(defects, analyze(source));
    }

    @Test
    void sampleIsDetected() throws Exception {
        List<Defect> defects = analyze(Files.readString(Path.of("../../samples/logic/InfiniteLoop.java")));
        assertEquals(List.of(4, 11), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }

    @Test
    void malformedInputIsSkipped() {
        assertThrows(RuleSkippedException.class, () -> analyze("class A { void run( {"));
    }
}
