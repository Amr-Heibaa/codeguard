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

class MethodLengthRuleTest {
    private final MethodLengthRule rule = new MethodLengthRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    private static String lines(int count) {
        return "x++;\n".repeat(count);
    }

    /** A class with one method whose body is {@code body}. */
    private static String method(String body) {
        return "class A { int x;\n  void run() {\n" + body + "}\n}\n";
    }

    private void assertLength(int expected, String body) {
        // Pad to the boundary: the body must be accepted at exactly 50 and flagged at 51.
        assertEquals(List.of(), analyze(method(body + lines(50 - expected))));
        List<Defect> defects = analyze(method(body + lines(51 - expected)));
        assertEquals(1, defects.size());
        assertTrue(defects.get(0).description().contains(" 51 "), defects.get(0).description());
    }

    @Test
    void fiftyLinesAcceptedFiftyOneFlaggedAtTheMethodName() {
        assertEquals(List.of(), analyze(method(lines(50))));
        Defect defect = analyze(method(lines(51))).get(0);
        assertEquals("QUAL-05", defect.ruleId());
        assertEquals(Category.QUALITY, defect.category());
        assertEquals(Severity.MEDIUM, defect.severity());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertEquals(new SourceLocation(2, 8, 2, 11), defect.location());
        assertEquals("Method 'run' is too long", defect.title());
    }

    @Test
    void blankCommentAndBraceOnlyLinesAreNotCounted() {
        assertLength(1, """

                \t
                // comment
                /* one line */ // two comments
                /* a
                   x++;

                   b */
                {
                }
                { } // braces and comment
                { {} }
                x++; // code with a comment counts
                """);
    }

    @Test
    void linesWithAnyOtherTokenAreCounted() {
        assertLength(6, """
                if (x > 0) {
                  x++; x++;
                } else {
                  ;
                }
                /* leading */ x = x
                    + 1;
                """);
    }

    @Test
    void textBlockLinesAreCountedExceptBlankOnes() {
        String block = "String s = \"\"\"\n  a\n\n \t\n  // b\n  \"\"\";\n";
        assertLength(4, block);
        assertLength(4, block.replace("\n", "\r\n"));
    }

    @Test
    void codeOnTheOuterBraceLinesIsCounted() {
        assertEquals(List.of(), analyze("class A { int x; void run() { x++;\n" + lines(48) + "x++; } }"));
        assertEquals(1, analyze("class A { int x; void run() { x++;\n" + lines(49) + "x++; } }").size());
    }

    @Test
    void signatureAndAnnotationLinesAreNotCounted() {
        assertEquals(List.of(), analyze("class A { int x;\n@Deprecated\nvoid run(\nint a,\nint b)\nthrows Error\n{\n"
                + lines(50) + "}\n}"));
    }

    @Test
    void emptyAbstractAndCleanMethodsAreAccepted() {
        assertEquals(List.of(), analyze("abstract class A { A() {} void e() {} abstract void f(); native void g(); }"));
        assertEquals(List.of(), analyze("interface I { void f(); default int g() { return 1; } }"));
    }

    @Test
    void constructorsAreMeasured() {
        assertEquals(List.of(), analyze("class A { int x; A() {\n" + lines(50) + "} }"));
        assertEquals("Constructor 'A' is too long",
                analyze("class A { int x; A() {\n" + lines(51) + "} }").get(0).title());
        Defect compact = analyze("record P(int a) { static int x;\n  P {\n" + lines(51) + "} }").get(0);
        assertEquals("Constructor 'P' is too long", compact.title());
        assertEquals(new SourceLocation(2, 3, 2, 4), compact.location());
    }

    @Test
    void lambdaLinesBelongToTheEnclosingMethod() {
        assertLength(3, "Runnable r = () -> {\n  x++;\n};\n");
    }

    @Test
    void membersOfNestedTypesAreNotCounted() {
        assertLength(2, """
                Object o = new Object() {
                  int f;
                  @Override
                  public String toString() {
                    return "";
                  }
                };
                """);
        assertLength(0, """
                class Local {
                  int f;
                  void g() { f++; }
                }
                @Deprecated
                final class Annotated { }
                record Pair(int a, int b) {
                  int sum() { return a + b; }
                }
                """);
    }

    @Test
    void aLongMethodOfANestedTypeIsReportedOnlyForItself() {
        for (String body : List.of(
                "new Object() {\nvoid inner() {\n" + lines(51) + "}\n};\n",
                "class Local {\nvoid inner() {\n" + lines(51) + "}\n}\n")) {
            assertEquals(List.of("Method 'inner' is too long"),
                    analyze(method(body)).stream().map(Defect::title).toList());
        }
    }

    @Test
    void codeAfterANestedTypeOnTheSameLineIsCounted() {
        assertLength(1, "class Local { int f; } x++;\n");
    }

    @Test
    void lineEndingsDoNotChangeTheCount() {
        assertEquals(List.of(), analyze(method(lines(50)).replace("\n", "\r\n")));
        assertEquals(1, analyze(method(lines(51)).replace("\n", "\r\n")).size());
    }

    @Test
    void findingsAreInSourceOrderAndReproducible() {
        String source = "class A { int x;\nvoid b() {\n" + lines(51) + "}\nA() {\n" + lines(52) + "}\n}";
        List<Defect> defects = analyze(source);
        assertEquals(List.of("QUAL-05-1", "QUAL-05-2"), defects.stream().map(Defect::id).toList());
        assertEquals(List.of(2, 55), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(defects, analyze(source));
    }

    @Test
    void sampleIsDetected() throws Exception {
        assertEquals(1, analyze(Files.readString(Path.of("../../samples/maintainability/LongMethod.java"))).size());
        assertEquals(List.of(), analyze(Files.readString(Path.of("../../samples/valid/ValidExample.java"))));
    }

    @Test
    void malformedInputIsSkipped() {
        assertThrows(RuleSkippedException.class, () -> analyze("class A { void run( {"));
    }
}
