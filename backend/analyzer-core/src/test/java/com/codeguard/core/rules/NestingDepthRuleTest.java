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

class NestingDepthRuleTest {
    private final NestingDepthRule rule = new NestingDepthRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    private int findings(String body) {
        return analyze("class A { int x; void run(int[] v) { " + body + " } }").size();
    }

    /** {@code body} inside {@code depth} nested ifs. */
    private static String ifs(int depth, String body) {
        return "if (x > 0) { ".repeat(depth) + body + " }".repeat(depth);
    }

    @Test
    void depthThreeAcceptedDepthFourFlaggedAtTheKeyword() {
        assertEquals(0, findings(ifs(3, "x++;")));
        Defect defect = analyze("""
                class A {
                  void run(int x) {
                    if (x > 0) {
                      for (;;) {
                        while (x > 1) {
                          if (x > 2) {
                            x++;
                          }
                        }
                      }
                    }
                  }
                }
                """).get(0);
        assertEquals("QUAL-04", defect.ruleId());
        assertEquals(Category.QUALITY, defect.category());
        assertEquals(Severity.MEDIUM, defect.severity());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertEquals(new SourceLocation(6, 11, 6, 13), defect.location());
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "if (x > 0) x++;", "for (;;) x++;", "for (int i : v) x++;", "while (x > 0) x++;", "do x++; while (x > 0);",
        "switch (x) { case 1: x++; }", "switch (x) { case 1 -> x++; default -> {} }",
        "x = switch (x) { case 1 -> 2; default -> 3; };"})
    void everyControlStructureIsOneLevel(String construct) {
        assertEquals(0, findings(ifs(2, construct)));
        assertEquals(1, findings(ifs(3, construct)));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "if (x > 0) { @ }", "if (x > 0) {} else { @ }", "for (;;) { @ }", "for (int i : v) { @ }", "while (x > 0) { @ }",
        "do { @ } while (x > 0);", "switch (x) { case 1: @ }", "switch (x) { case 1 -> { @ } }",
        "x = switch (x) { default -> { @ yield 1; } };"})
    void everyControlStructureAddsOneLevelToItsContent(String construct) {
        assertEquals(0, findings(construct.replace("@", ifs(2, "x++;"))));
        assertEquals(1, findings(construct.replace("@", ifs(3, "x++;"))));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{ @ }", "label: @", "synchronized (this) { @ }", "try { @ } finally {}", "try {} catch (Error e) { @ }",
        "try {} finally { @ }", "Runnable r = () -> { @ };", "/* if (x) { if (x) { */ @ // while (x) {"})
    void otherConstructsAddNoLevelAndDoNotResetIt(String construct) {
        String close = construct.endsWith("{") ? "\n" : "";
        assertEquals(0, findings(construct.replace("@", ifs(3, "x++;")) + close));
        assertEquals(1, findings(construct.replace("@", ifs(4, "x++;")) + close));
        assertEquals(1, findings(ifs(3, construct.replace("@", "if (x > 0) x++;") + close)));
    }

    @Test
    void conditionalExpressionsAreNotControlStructures() {
        assertEquals(0, findings(ifs(3, "x = x > 0 ? x > 1 ? 1 : 2 : 3;")));
    }

    @Test
    void elseIfStaysOnTheLevelOfItsChain() {
        String chain = "if (x == 1) {} else if (x == 2) {} else if (x == 3) {} else if (x == 4) {} else if (x == 5) { @ }";
        assertEquals(0, findings(chain.replace("@", ifs(2, "x++;"))));
        assertEquals(1, findings(chain.replace("@", ifs(3, "x++;"))));
        assertEquals(1, findings(ifs(3, chain.replace("@", ""))));
    }

    @Test
    void ifInsideAnElseBlockIsOneLevelDeeper() {
        assertEquals(0, findings("if (x == 1) {} else { if (x == 2) {} else { if (x == 3) {} } }"));
        assertEquals(1, findings("if (x == 1) {} else { if (x == 2) {} else { if (x == 3) {} else { if (x == 4) {} } } }"));
    }

    @Test
    void siblingsDoNotAccumulate() {
        assertEquals(0, findings("if (x > 0) {} ".repeat(10) + ifs(3, "x++;") + ifs(3, "x++;")));
    }

    @Test
    void eachFourthLevelStructureIsReportedOnceRegardlessOfDeeperOnes() {
        assertEquals(1, findings(ifs(7, "x++;")));
        assertEquals(2, findings(ifs(3, "if (x > 0) {} while (x > 1) {}")));
    }

    @Test
    void nestedTypesStartAgainAtDepthOne() {
        for (String type : List.of("new Object() { void f(int x) { @ } };", "class L { void f(int x) { @ } }",
                "record R(int x) { void f() { @ } }")) {
            assertEquals(0, findings(ifs(3, type.replace("@", ifs(3, "x++;")))), type);
            assertEquals(1, findings(ifs(3, type.replace("@", ifs(4, "x++;")))), type);
        }
    }

    @Test
    void codeAfterANestedTypeKeepsItsOwnDepth() {
        assertEquals(1, findings(ifs(3, "class L {} if (x > 0) {}")));
    }

    @Test
    void constructorsInitializersAndFieldLambdasAreChecked() {
        for (String member : List.of("A() { @ }", "{ @ }", "static { @ }", "Runnable r = () -> { @ };")) {
            assertEquals(0, analyze("class A { static int x; " + member.replace("@", ifs(3, "x++;")) + " }").size());
            assertEquals(1, analyze("class A { static int x; " + member.replace("@", ifs(4, "x++;")) + " }").size());
        }
    }

    @Test
    void emptyMethodsAreAccepted() {
        assertEquals(List.of(), analyze("abstract class A { void run() {} abstract void f(); }"));
    }

    @Test
    void findingsAreInSourceOrderAndReproducible() {
        String source = "class A { int x;\nvoid a() {\n" + ifs(4, "x++;") + "}\nvoid b() {\n" + ifs(4, "x++;") + "}\n}";
        List<Defect> defects = analyze(source);
        assertEquals(List.of("QUAL-04-1", "QUAL-04-2"), defects.stream().map(Defect::id).toList());
        assertEquals(List.of(3, 5), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(defects, analyze(source));
    }

    @Test
    void longElseIfChainDoesNotOverflowTheStack() {
        assertEquals(0, findings("if (x == 0) {}" + " else if (x == 1) {}".repeat(1_000)));
    }

    @Test
    void sampleIsDetected() throws Exception {
        assertEquals(1, analyze(Files.readString(Path.of("../../samples/maintainability/DeepNesting.java"))).size());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }

    @Test
    void malformedInputIsSkipped() {
        assertThrows(RuleSkippedException.class, () -> analyze("class A { void run( {"));
    }
}
