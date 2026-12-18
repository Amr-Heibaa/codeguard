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

class DivisionByZeroRuleTest {
    private final DivisionByZeroRule rule = new DivisionByZeroRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    private List<Defect> inMethod(String body) {
        return analyze("class A { static final int ZERO = 0; final long none = 0L; static final int ONE = 1; int field = 0; "
                + "interface K { int NIL = 0; } "
                + "void run(int n, long m, double d, float f, Integer boxed) { int x = 1; " + body + " } }");
    }

    @Test
    void literalZeroIsReportedAtTheDivision() {
        Defect defect = analyze("class A {\n  int half(int n) {\n    return n / 0;\n  }\n}\n").get(0);
        assertEquals("LOG-07", defect.ruleId());
        assertEquals(Category.LOGIC, defect.category());
        assertEquals(Severity.HIGH, defect.severity());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertEquals("Division by zero", defect.title());
        assertEquals(new SourceLocation(3, 12, 3, 17), defect.location());
    }

    @ParameterizedTest
    @ValueSource(strings = {"x = n / 0;", "x = n % 0;", "x = n / (0);", "x = n / -0;", "long r = m / 0L;", "x = n / 0x0;",
        "x = n / ZERO;", "long r = m % none;", "x = n / (ONE - 1);", "x = n / (2 * 0);", "x /= 0;", "x %= ZERO;",
        "final int z = 0; x = n / z;", "int z = 0; x = n / z;", "int z = ZERO; x = n / z;", "x = boxed / 0;",
        "char c = 'a'; x = c / 0;", "x = n / '\\0';", "x = 1 / 0;"})
    void integralDivisionByAConstantZeroIsReported(String code) {
        assertEquals(1, inMethod(code).size(), code);
    }

    @Test
    void remainderHasItsOwnTitle() {
        assertEquals("Remainder by zero", inMethod("x = n % 0;").get(0).title());
    }

    @ParameterizedTest
    @ValueSource(strings = {"x = n / 2;", "x = n / ONE;", "x = n / x;", "x = n / field;", "int z = 0; z = n; x = n / z;",
        "int z = 0; z++; x = n / z;", "double r = d / 0;", "double r = n / 0.0;", "float r = f % 0;", "double r = n / 0.0d;",
        "x = n / (n - n);", "x = n / (1 - 1 + 1);", "x = n / Integer.parseInt(\"0\");", "x /= 3;", "x = n * 0;"})
    void nonzeroFloatingAndUnknownDivisorsAreAccepted(String code) {
        assertEquals(List.of(), inMethod(code), code);
    }

    @Test
    void qualifiedConstantsAreNotFollowed() {
        assertEquals(List.of(), inMethod("x = n / A.ZERO; x = n / K.NIL;"));
    }

    @Test
    void unresolvedTypesAreNotGuessed() {
        assertEquals(List.of(), analyze("import org.example.Money; class A { Object run(Money m) { return m.value() / 0; } }"));
    }

    @Test
    void circularConstantsDoNotLoop() {
        assertEquals(List.of(), analyze("class A { static final int P = Q; static final int Q = P; int run(int n) { return n / P; } }"));
    }

    @Test
    void findingsAreInSourceOrderAndReproducible() {
        String source = "class A { int run(int n) {\nint a = n / 0;\nint b = n % 0;\nreturn a + b; } }";
        List<Defect> defects = analyze(source);
        assertEquals(List.of(2, 3), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of("LOG-07-1", "LOG-07-2"), defects.stream().map(Defect::id).toList());
        assertEquals(defects, analyze(source));
    }

    @Test
    void sampleIsDetected() throws Exception {
        List<Defect> defects = analyze(Files.readString(Path.of("../../samples/logic/DivisionByZero.java")));
        assertEquals(List.of(5, 6), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }

    @Test
    void malformedInputIsSkipped() {
        assertThrows(RuleSkippedException.class, () -> analyze("class A { void run( {"));
    }
}
