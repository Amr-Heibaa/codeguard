package com.codeguard.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

class MissingReturnRuleTest {
    private final MissingReturnRule rule = new MissingReturnRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, CompilerAnalyzer.analyze("Sample.java", source).diagnostics()));
    }

    @Test
    void missingReturnComesFromJavacAtTheMethodBody() {
        Defect defect = analyze("class A {\n  int sign(int x) {\n    if (x > 0) {\n      return 1;\n    }\n  }\n}\n").get(0);
        assertEquals("LOG-05", defect.ruleId());
        assertEquals(Category.LOGIC, defect.category());
        assertEquals(Severity.CRITICAL, defect.severity());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertEquals("Missing return statement", defect.title());
        assertEquals(new SourceLocation(2, 19, 6, 4), defect.location());
    }

    @ParameterizedTest
    @ValueSource(strings = {"int f(int x) { if (x > 0) return 1; }", "int f(int x) { if (x > 0) return 1; else if (x < 0) return -1; }",
        "int f(int x) { while (x > 0) { return 1; } }", "int f(int x) { switch (x) { case 1: return 1; } }",
        "String f(boolean b) { if (b) { return \"y\"; } }", "int f(int x) { try { return x; } catch (RuntimeException e) { } }"})
    void pathsWithoutReturnAreReported(String method) {
        assertEquals(1, analyze("class A { " + method + " }").size(), method);
    }

    @ParameterizedTest
    @ValueSource(strings = {"int f(int x) { if (x > 0) return 1; return 0; }", "int f(int x) { if (x > 0) return 1; else return 0; }",
        "int f() { while (true) { } }", "int f() { throw new IllegalStateException(); }", "void f(int x) { if (x > 0) return; }",
        "int f(int x) { switch (x) { case 1: return 1; default: return 2; } }", "int f(int x) { return switch (x) { default -> 1; }; }",
        "int f(int x) { try { return x; } finally { } }", "abstract int g();"})
    void completeMethodsAreAccepted(String method) {
        assertEquals(List.of(), analyze("abstract class A { " + method + " }"), method);
    }

    @Test
    void eachMethodIsReportedOnce() {
        assertEquals(2, analyze("class A { int f(int x) { if (x > 0) return 1; } int g(int x) { if (x > 0) return 1; } }").size());
    }

    @Test
    void sampleIsDetected() throws Exception {
        List<Defect> defects = analyze(Files.readString(Path.of("../../samples/logic/MissingReturn.java")));
        assertEquals(List.of(2), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }
}
