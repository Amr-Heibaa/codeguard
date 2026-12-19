package com.codeguard.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.ast.SharedAnalysisContext;
import com.codeguard.core.compiler.CompilerAnalyzer;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Severity;
import com.codeguard.core.contract.SourceLocation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class DeadCodeRuleTest {
    private final DeadCodeRule rule = new DeadCodeRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, CompilerAnalyzer.analyze("Sample.java", source).diagnostics()));
    }

    private List<Defect> inMethod(String body) {
        return analyze("class A { int x; void run(int n) { " + body + " } }");
    }

    @Test
    void statementAfterReturnComesFromJavac() {
        Defect defect = analyze("class A {\n  int f() {\n    return 1;\n    x++;\n  }\n  int x;\n}\n").get(0);
        assertEquals("LOG-02", defect.ruleId());
        assertEquals(Category.LOGIC, defect.category());
        assertEquals(Severity.MEDIUM, defect.severity());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertEquals("Dead code", defect.title());
        assertEquals(new SourceLocation(4, 5, 4, 9), defect.location());
    }

    @ParameterizedTest
    @ValueSource(strings = {"return; x++;", "throw new RuntimeException(); x++;", "while (true) {} x++;", "for (;;) {} x++;",
        "while (n > 0) { break; x++; }", "while (n > 0) { continue; x++; }", "while (false) { x++; }"})
    void javacUnreachableStatementsAreReported(String body) {
        assertEquals(List.of("Dead code"), inMethod(body).stream().map(Defect::title).toList(), body);
    }

    @Test
    void branchOfALiteralConditionIsReportedAtTheBranch() {
        Defect defect = analyze("class A {\n  int x;\n  void run() {\n    if (false) {\n      x++;\n    }\n  }\n}\n").get(0);
        assertEquals("Branch that never runs", defect.title());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertEquals(new SourceLocation(4, 16, 6, 6), defect.location());
        assertTrue(inMethod("if (true) { x++; } else { x--; }").get(0).description().contains("'else' branch can never run"));
        assertEquals(1, inMethod("if ((false)) x++;").size());
    }

    @ParameterizedTest
    @ValueSource(strings = {"if (true) { x++; }", "if (false) {}", "if (false) { /* off */ }", "if (true) x++; else ;",
        "if (n > 0) { x++; } else { x--; }", "if (n > 0) return; x++;", "while (n > 0) { if (n == 2) break; x++; }",
        "switch (n) { case 1: x++; break; default: x--; }", "for (int i = 0; i < n; i++) { if (i == 3) continue; x++; }"})
    void reachableCodeAndEmptyDeadBranchesAreAccepted(String body) {
        assertEquals(List.of(), inMethod(body), body);
    }

    @Test
    void javacFindingInsideADeadBranchIsPartOfIt() {
        assertEquals(List.of("Branch that never runs"), inMethod("if (false) { return; x++; }").stream().map(Defect::title).toList());
    }

    @Test
    void nestedScopesAreChecked() {
        List<Defect> defects = inMethod("if (n > 0) { while (n > 1) { if (false) { x++; } } } Runnable r = () -> { return; };");
        assertEquals(List.of("Branch that never runs"), defects.stream().map(Defect::title).toList());
    }

    @Test
    void findingsAreInSourceOrderAndReproducible() {
        String source = "class A { int x;\nvoid a() { if (false) {\nx++; } }\nint b() { return 1;\n }\nvoid c() { return;\nx++; }\n}";
        List<Defect> defects = analyze(source);
        assertEquals(List.of(2, 7), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of("LOG-02-1", "LOG-02-2"), defects.stream().map(Defect::id).toList());
        assertEquals(defects, analyze(source));
    }

    @Test
    void sampleIsDetected() throws Exception {
        List<Defect> defects = analyze(Files.readString(Path.of("../../samples/logic/DeadCode.java")));
        assertEquals(List.of(3, 7), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }
}
