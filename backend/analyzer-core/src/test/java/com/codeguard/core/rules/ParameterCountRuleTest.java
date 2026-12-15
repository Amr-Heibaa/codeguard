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

class ParameterCountRuleTest {
    private static final String FIVE = "int a, int b, int c, int d, int e";
    private static final String SIX = FIVE + ", int f";

    private final ParameterCountRule rule = new ParameterCountRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    private List<String> titles(String source) {
        return analyze(source).stream().map(Defect::title).toList();
    }

    @Test
    void fiveAcceptedSixFlaggedAtTheMethodName() {
        assertEquals(List.of(), analyze("class A {\n  void run(" + FIVE + ") {}\n}"));
        Defect defect = analyze("class A {\n  void run(" + SIX + ") {}\n}").get(0);
        assertEquals("QUAL-06", defect.ruleId());
        assertEquals(Category.QUALITY, defect.category());
        assertEquals(Severity.MEDIUM, defect.severity());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertEquals(new SourceLocation(2, 8, 2, 11), defect.location());
        assertEquals("Method 'run' has too many parameters", defect.title());
        assertEquals("Method 'run' declares 6 parameters; the limit is 5.", defect.description());
    }

    @Test
    void constructorsAreChecked() {
        assertEquals(List.of(), analyze("class A { A(" + FIVE + ") {} }"));
        assertEquals(List.of("Constructor 'A' has too many parameters"), titles("class A { A(" + SIX + ") {} }"));
    }

    @Test
    void noParametersIsAccepted() {
        assertEquals(List.of(), analyze("class A { A() {} void run() {} }"));
    }

    @Test
    void bodilessMethodsAreChecked() {
        assertEquals(2, analyze("interface I { void f(" + SIX + "); void g(" + SIX + "); void h(" + FIVE + "); }").size());
    }

    @Test
    void varargsCountsOnceAndReceiverAndTypeParametersDoNotCount() {
        assertEquals(List.of(), analyze("class A { void f(int a, int b, int c, int d, int... e) {} }"));
        assertEquals(1, analyze("class A { void f(" + FIVE + ", int... f) {} }").size());
        assertEquals(List.of(), analyze("class A { void f(A this, " + FIVE + ") {} }"));
        assertEquals(List.of(), analyze("class A { <P, Q, R, S, T, U> void f(" + FIVE + ") {} }"));
    }

    @Test
    void commentsAnnotationsAndGenericCommasDoNotChangeTheCount() {
        assertEquals(List.of(), analyze("import java.util.Map; class A { void f(Map<String, Map<String, String>> a,"
                + " /* int x, int y, */ @SuppressWarnings({\"a\", \"b\"}) final int b, int c, int d, int e) {} }"));
    }

    @Test
    void lambdaParametersAndRecordComponentsAreOutOfScope() {
        assertEquals(List.of(), analyze("interface F { int f(int[] a); }"
                + " class A { void run() { var o = (Six) (a, b, c, d, e, f) -> a; } }"));
        assertEquals(List.of(), analyze("record P(" + SIX + ") { P {} }"));
        assertEquals(1, analyze("record P(" + SIX + ") { P(" + SIX + ") { this.a = a; } }").size());
    }

    @Test
    void nestedDeclarationsAreCountedSeparately() {
        assertEquals(List.of(), analyze("class A { void outer(int a, int b, int c) {"
                + " class L { void inner(int d, int e, int f) {} } } }"));
        assertEquals(List.of("Method 'inner' has too many parameters"), titles("class A { void outer(int a) {"
                + " new Object() { void inner(" + SIX + ") {} }; } }"));
    }

    @Test
    void overloadsAreReportedInSourceOrderAndReproducibly() {
        String source = "class A {\nvoid f(" + SIX + ") {}\nvoid f(" + SIX + ", int g) {}\n}";
        List<Defect> defects = analyze(source);
        assertEquals(List.of("QUAL-06-1", "QUAL-06-2"), defects.stream().map(Defect::id).toList());
        assertEquals(List.of(2, 3), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(defects, analyze(source));
    }

    @Test
    void sampleIsDetected() throws Exception {
        assertEquals(1, analyze(Files.readString(Path.of("../../samples/maintainability/TooManyParameters.java"))).size());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }

    @Test
    void malformedInputIsSkipped() {
        assertThrows(RuleSkippedException.class, () -> analyze("class A { void run( {"));
    }
}
