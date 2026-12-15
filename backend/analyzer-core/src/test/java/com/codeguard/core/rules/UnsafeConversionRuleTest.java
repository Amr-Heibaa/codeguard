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
import java.util.List;
import org.junit.jupiter.api.Test;

class UnsafeConversionRuleTest {

    private static List<Defect> run(String source) {
        return new UnsafeConversionRule().analyze(SharedAnalysisContext.of("A.java", source, List.of()));
    }

    private static List<Integer> lines(List<Defect> defects) {
        return defects.stream().map(d -> d.location().startLine()).toList();
    }

    @Test
    void ruleMatchesCatalog() {
        var rule = new UnsafeConversionRule();
        assertEquals("VAR-05", rule.id());
        assertEquals(Category.VARIABLE, rule.category());
    }

    @Test
    void narrowingPrimitiveCastsAreReported() {
        String src = """
                class A {
                    void m(double d, long l, int i, char c, short s) {
                        int a = (int) d;
                        int b = (int) l;
                        byte e = (byte) i;
                        short f = (short) c;
                        char g = (char) s;
                        float h = (float) d;
                    }
                }
                """;
        List<Defect> defects = run(src);
        assertEquals(List.of(3, 4, 5, 6, 7, 8), lines(defects));
        Defect first = defects.get(0);
        assertEquals("VAR-05-1", first.id());
        assertEquals(Severity.MEDIUM, first.severity());
        assertEquals(Confidence.POTENTIAL, first.confidence());
        assertEquals(new SourceLocation(3, 17, 3, 24), first.location());
        assertTrue(first.description().contains("double") && first.description().contains("int"), first.description());
    }

    @Test
    void wideningAndIdentityCastsAreSafe() {
        String src = """
                class A {
                    void m(int i, long l, char c, byte b, float f) {
                        long a = (long) i;
                        double d = (double) l;
                        int e = (int) c;
                        short s = (short) b;
                        double g = (double) f;
                        int h = (int) i;
                    }
                }
                """;
        assertEquals(List.of(), run(src));
    }

    @Test
    void constantsThatFitTheTargetAreSafeButOverflowingOnesAreNot() {
        String src = """
                class A {
                    void m() {
                        byte a = (byte) 10;
                        char b = (char) 65;
                        short c = (short) -5;
                        byte d = (byte) 200;
                        int e = (int) 3.9;
                    }
                }
                """;
        assertEquals(List.of(6, 7), lines(run(src)));
    }

    @Test
    void uncheckedGenericCastsAreReported() {
        String src = """
                import java.util.List;
                import java.util.Map;
                class A<T> {
                    void m(Object o, List raw) {
                        List<String> a = (List<String>) o;
                        Map<String, Integer> b = (Map<String, Integer>) raw;
                        T c = (T) o;
                    }
                }
                """;
        List<Defect> defects = run(src);
        assertEquals(List.of(5, 6, 7), lines(defects));
        assertTrue(defects.get(0).description().startsWith("Unchecked cast"), defects.get(0).description());
    }

    @Test
    void checkedReferenceCastsAreSafe() {
        String src = """
                import java.util.ArrayList;
                import java.util.List;
                class A {
                    void m(Object o, List<String> items) {
                        String s = (String) o;
                        List<?> any = (List<?>) o;
                        ArrayList<String> list = (ArrayList<String>) items;
                        Integer boxed = (Integer) o;
                    }
                }
                """;
        assertEquals(List.of(), run(src));
    }

    @Test
    void unknownSourceTypesAreSkippedNotGuessed() {
        String src = """
                import org.example.Thing;
                class A {
                    void m(Thing t) {
                        int a = (int) t.value();
                        java.util.List<String> b = (java.util.List<String>) t.items();
                        int c = (int) missing;
                    }
                }
                """;
        assertEquals(List.of(), run(src));
    }

    @Test
    void malformedSourceIsSkipped() {
        assertThrows(RuleSkippedException.class, () -> run("class A { void m( }"));
    }
}
