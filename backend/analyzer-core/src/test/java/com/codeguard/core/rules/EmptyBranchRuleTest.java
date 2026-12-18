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

class EmptyBranchRuleTest {
    private final EmptyBranchRule rule = new EmptyBranchRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    private List<Defect> inMethod(String body) {
        return analyze("class A { int x; void run() { " + body + " } }");
    }

    private Defect only(String body) {
        List<Defect> defects = inMethod(body);
        assertEquals(1, defects.size(), body);
        return defects.get(0);
    }

    @Test
    void emptyIfIsReportedAtTheBranch() {
        Defect defect = analyze("""
                class A {
                  void run(boolean b) {
                    if (b) {
                    }
                  }
                }
                """).get(0);
        assertEquals("LOG-03", defect.ruleId());
        assertEquals(Category.LOGIC, defect.category());
        assertEquals(Severity.MEDIUM, defect.severity());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertEquals("Empty 'if' branch", defect.title());
        assertEquals("Sample.java", defect.fileName());
        assertEquals(new SourceLocation(3, 12, 4, 6), defect.location());
    }

    @Test
    void emptyElseIsReportedAtTheBranch() {
        Defect defect = analyze("""
                class A {
                  int x;
                  void run(boolean b) {
                    if (b) {
                      x++;
                    } else {
                    }
                  }
                }
                """).get(0);
        assertEquals("Empty 'else' branch", defect.title());
        assertEquals(new SourceLocation(6, 12, 7, 6), defect.location());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{ }", ";", "{ ; }", "{ ;; }", "{ {} }", "{ { ; } {} }"})
    void branchWithoutCodeIsEmpty(String branch) {
        assertTrue(only("if (x > 0) " + branch).description().contains("has no code"));
        assertTrue(only("if (x > 0) x++; else " + branch).description().contains("has no code"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{ /* todo */ }", "{ // intentionally empty\n }", "{ /** doc */ }", "{ /* a */ ; }",
        "{ { /* nested */ } }", "{ // x++;\n }"})
    void commentOnlyBranchIsEmptyEvenWhenMarkedIntentional(String branch) {
        assertTrue(only("if (x > 0) " + branch).description().contains("contains only comments"));
        assertTrue(only("if (x > 0) x++; else " + branch).description().contains("contains only comments"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"x++;", "{ x++; }", "{ /* why */ x++; }", "{ ; x++; }", "{ { x++; } }", "return;", "{ return; }",
        "{ int y; }", "{ class L {} }", "{ while (x > 0) {} }", "{ try {} finally {} }", "{ synchronized (this) {} }"})
    void populatedBranchIsAccepted(String branch) {
        assertEquals(List.of(), inMethod("if (x > 0) " + branch));
        assertEquals(List.of(), inMethod("if (x > 0) " + branch + " else " + branch));
    }

    @Test
    void ifAndElseAreReportedSeparately() {
        assertEquals(List.of("Empty 'if' branch", "Empty 'else' branch"),
                inMethod("if (x > 0) {} else {}").stream().map(Defect::title).toList());
    }

    @Test
    void elseIfIsNotAnEmptyElse() {
        assertEquals(List.of(), inMethod("if (x == 1) x++; else if (x == 2) x--; else x = 0;"));
        assertEquals(List.of("Empty 'if' branch"),
                inMethod("if (x == 1) x++; else if (x == 2) {} else x = 0;").stream().map(Defect::title).toList());
        assertEquals(List.of("Empty 'else' branch"),
                inMethod("if (x == 1) x++; else if (x == 2) x--; else {}").stream().map(Defect::title).toList());
    }

    @Test
    void onlyTheInnermostEmptyBranchOfNestedIfsIsReported() {
        assertEquals("Empty 'if' branch", only("if (x > 0) { if (x > 1) {} }").title());
        assertEquals("Empty 'else' branch", only("if (x > 0) { if (x > 1) x++; else {} } else { x--; }").title());
    }

    @Test
    void danglingElseBelongsToTheInnerIf() {
        assertEquals("Empty 'else' branch", only("if (x > 0) if (x > 1) x++; else ;").title());
    }

    @ParameterizedTest
    @ValueSource(strings = {"while (x > 0) {}", "for (;;) ;", "do {} while (x > 0);", "switch (x) { case 1: }",
        "switch (x) { default -> {} }", "try {} catch (RuntimeException e) {}", "{}", ";", "Runnable r = () -> {};"})
    void otherEmptyConstructsAreOutOfScope(String construct) {
        assertEquals(List.of(), inMethod(construct));
    }

    @ParameterizedTest
    @ValueSource(strings = {"while (x > 0) { @ }", "switch (x) { case 1: @ }", "try { @ } finally {}",
        "Runnable r = () -> { @ };", "new Object() { void f() { @ } };", "class L { L() { @ } }"})
    void branchesInsideOtherConstructsAreChecked(String construct) {
        only(construct.replace("@", "if (x > 0) {}"));
    }

    @Test
    void suggestionNeverDropsCodeThatStillRuns() {
        assertTrue(only("if (x > 0) {}").suggestedFix().contains("side effects"));
        assertTrue(only("if (x > 0) {} else { x++; }").suggestedFix().contains("invert the condition"));
        assertTrue(only("if (x > 0) {} else if (x < 0) { x++; }").suggestedFix().contains("invert the condition"));
        assertTrue(inMethod("if (x > 0) {} else {}").get(0).suggestedFix().contains("side effects"));
        assertTrue(only("if (x > 0) x++; else {}").suggestedFix().contains("remove the 'else'"));
    }

    @Test
    void findingsAreInSourceOrderAndReproducible() {
        String source = "class A { int x; void run() {\nif (x > 0) { if (x > 1)\n{} }\nelse\n{}\nif (x > 2)\n{}\n} }";
        List<Defect> defects = analyze(source);
        assertEquals(List.of(3, 5, 7), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of("LOG-03-1", "LOG-03-2", "LOG-03-3"), defects.stream().map(Defect::id).toList());
        assertEquals(defects, analyze(source));
    }

    @Test
    void longElseIfChainDoesNotOverflowTheStack() {
        assertEquals(1_001, inMethod("if (x == 0) {}" + " else if (x == 1) {}".repeat(1_000)).size());
    }

    @Test
    void sampleIsDetected() throws Exception {
        List<Defect> defects = analyze(Files.readString(Path.of("../../samples/logic/EmptyBranch.java")));
        assertEquals(List.of(3, 8, 14), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }

    @Test
    void malformedInputIsSkipped() {
        assertThrows(RuleSkippedException.class, () -> analyze("class A { void run( {"));
    }
}
