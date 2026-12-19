package com.codeguard.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.ast.SharedAnalysisContext;
import com.codeguard.core.compiler.CompilerAnalyzer;
import com.codeguard.core.compiler.VariableRules;
import com.codeguard.core.contract.AnalysisContext;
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

class ConditionalExpressionRuleTest {
    private final ConditionalExpressionRule rule = new ConditionalExpressionRule();

    /** Like the engine: javac first, then the shared AST. */
    private static AnalysisContext context(String source) {
        return SharedAnalysisContext.of("Sample.java", source, CompilerAnalyzer.analyze("Sample.java", source).diagnostics());
    }

    private List<Defect> analyze(String source) {
        return rule.analyze(context(source));
    }

    private List<String> titles(String body) {
        return analyze("class A { int x; double d; boolean flag; String s; Integer boxed; "
                + "boolean run(int n, String t) { " + body + " return false; } }").stream().map(Defect::title).toList();
    }

    @Test
    void incomparableTypesComeFromJavac() {
        Defect defect = analyze("class A {\n  boolean f(String s, Integer i) {\n    return s == i;\n  }\n}\n").get(0);
        assertEquals("LOG-01", defect.ruleId());
        assertEquals(Category.LOGIC, defect.category());
        assertEquals(Severity.HIGH, defect.severity());
        assertEquals(Confidence.POTENTIAL, defect.confidence());
        assertEquals(new SourceLocation(3, 12, 3, 18), defect.location());
        assertTrue(defect.description().contains("incomparable types"));
    }

    @Test
    void nonBooleanConditionIsLeftToVar04() {
        String source = "class A { boolean f(int x) { if (x = 5) return true; return false; } }";
        assertEquals(List.of(), analyze(source));
        assertEquals(1, VariableRules.all().get(2).analyze(context(source)).size());
    }

    @Test
    void booleanAssignmentAsConditionIsPotential() {
        Defect defect = analyze("class A { boolean flag; void f() { if (flag = true) { flag = false; } } }").get(0);
        assertEquals("Assignment used as a condition", defect.title());
        assertEquals(Confidence.POTENTIAL, defect.confidence());
        for (String loop : List.of("while (flag = false) {}", "do {} while ((flag = true));", "x = (flag = true) ? 1 : 2;",
                "for (; flag = true;) { break; }")) {
            assertEquals(List.of("Assignment used as a condition"), titles(loop), loop);
        }
    }

    @Test
    void literalConditionsWithoutDeadBranchAreReported() {
        assertEquals(List.of("Condition is always true"), titles("if (true) { x++; }"));
        assertEquals(List.of("Condition is always true"), titles("x = true ? 1 : 2;"));
        assertEquals(List.of("Condition is always false"), titles("x = (false) ? 1 : 2;"));
        // A dead branch is LOG-02's finding, not this rule's.
        assertEquals(List.of(), titles("if (false) { x++; }"));
        assertEquals(List.of(), titles("if (true) { x++; } else { x--; }"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"if (x == x) {}", "if (n != n) {}", "if (x < x) {}", "if (this.x >= this.x) {}", "if (flag && flag) {}",
        "if (flag || (flag)) {}", "if (s == s) {}", "if (1 == 1) {}"})
    void operandComparedWithItselfIsDefinite(String code) {
        assertEquals(List.of("Operand compared with itself"), titles(code), code);
    }

    @ParameterizedTest
    @ValueSource(strings = {"if (d != d) {}", "if (x == n) {}", "if (next() == next()) {}", "if (x++ == x++) {}",
        "if (s.length() == s.length()) {}", "if (x + 1 == x + 2) {}"})
    void nanTestsCallsAndDifferentOperandsAreAccepted(String code) {
        assertEquals(List.of(), analyze("class A { int x; double d; String s; int next() { return 1; } void run(int n) { "
                + code + " } }").stream().map(Defect::title).toList(), code);
    }

    @ParameterizedTest
    @ValueSource(strings = {"if (t == \"yes\") {}", "if (\"no\" != t) {}", "flag = s == \"\";"})
    void stringLiteralComparedByIdentityIsPotential(String code) {
        List<Defect> defects = analyze("class A { boolean flag; String s; void run(String t) { " + code + " } }");
        assertEquals(1, defects.size(), code);
        assertTrue(defects.get(0).title().startsWith("String compared with"));
        assertEquals(Confidence.POTENTIAL, defects.get(0).confidence());
        assertTrue(defects.get(0).suggestedFix().contains(".equals("));
    }

    @Test
    void nullChecksEqualsCallsAndLiteralPairsAreAccepted() {
        assertEquals(List.of(), titles("if (t == null) {} if (null != t) {} if (t.equals(\"a\")) {} if (t == s) {}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"if (x > 0 && n < 10) {}", "while (x < n) { x++; }", "x = flag ? 1 : 2;", "if (flag) {} else {}",
        "for (int i = 0; i < n; i++) {}", "if (boxed == null) {}", "if (x == 0) { if (n == 1) { x++; } }"})
    void correctConditionsAreAccepted(String code) {
        assertEquals(List.of(), titles(code), code);
    }

    @Test
    void findingsAreInSourceOrderAndReproducible() {
        String source = "class A { boolean f; int x;\nvoid run(String t) {\nif (t == \"a\") {}\nif (x == x) {}\nif (f = true) {}\n} }";
        List<Defect> defects = analyze(source);
        assertEquals(List.of(3, 4, 5), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of("LOG-01-1", "LOG-01-2", "LOG-01-3"), defects.stream().map(Defect::id).toList());
        assertEquals(defects, analyze(source));
    }

    @Test
    void withoutAnAstOnlyJavacFindingsAreReported() {
        // A local enum is valid Java 21 that JavaParser 3.28.2 cannot parse (RULE_CATALOG).
        String source = "class A { boolean f(String s, Integer i) { enum E { X } if (s == \"a\") {} return s == i; } }";
        assertTrue(context(source).ast().compilationUnit().isEmpty());
        assertEquals(List.of("Incorrect conditional expression"), analyze(source).stream().map(Defect::title).toList());
    }

    @Test
    void sampleIsDetected() throws Exception {
        List<Defect> defects = analyze(Files.readString(Path.of("../../samples/logic/IncorrectCondition.java")));
        assertEquals(List.of(3, 6, 9), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }
}
