package com.codeguard.core.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.ast.SharedAnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.SourceLocation;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class VariableRulesTest {

    private record Run(List<Defect> defects, List<String> limitations) {
        List<String> ruleIds() {
            return defects.stream().map(Defect::ruleId).toList();
        }
    }

    private static Run run(String source) {
        var out = CompilerAnalyzer.analyze("A.java", source);
        var ctx = SharedAnalysisContext.of("A.java", source, out.diagnostics());
        List<Defect> defects = Stream.concat(SyntaxRules.all().stream(), VariableRules.all().stream())
                .flatMap(r -> r.analyze(ctx).stream()).toList();
        return new Run(defects, out.limitations().stream().map(Limitation::code).toList());
    }

    @Test
    void rulesMatchCatalog() {
        assertEquals(List.of("VAR-02", "VAR-03", "VAR-04"), VariableRules.all().stream().map(AnalysisRule::id).toList());
        VariableRules.all().forEach(r -> assertEquals(Category.VARIABLE, r.category()));
    }

    @Test
    void undefinedVariableIsVar02AtTheName() {
        Run r = run("class A {\n    int f() {\n        return y;\n    }\n}\n");
        assertEquals(List.of("VAR-02"), r.ruleIds());
        Defect d = r.defects().get(0);
        assertEquals(new SourceLocation(3, 16, 3, 17), d.location());
        assertEquals("VAR-02-1", d.id());
        assertEquals("A.java", d.fileName());
    }

    @Test
    void undefinedFieldAccessIsVar02() {
        assertEquals(List.of("VAR-02"), run("class A { int f() { return this.missing; } }\n").ruleIds());
    }

    @Test
    void uninitializedLocalIsVar03() {
        Run r = run("class A {\n    int f() {\n        int x;\n        return x;\n    }\n}\n");
        assertEquals(List.of("VAR-03"), r.ruleIds());
        assertEquals(new SourceLocation(4, 16, 4, 17), r.defects().get(0).location());
    }

    @Test
    void incompatibleAndLossyAssignmentsAreVar04() {
        assertEquals(List.of("VAR-04"), run("class A { void m() { int x = \"text\"; } }\n").ruleIds());
        assertEquals(List.of("VAR-04"), run("class A { void m() { int x = 1.5; } }\n").ruleIds());
        assertEquals(List.of("VAR-04"), run("class A { String m() { return 42; } }\n").ruleIds());
    }

    @Test
    void correctCodeHasNoVariableFindings() {
        String ok = """
                import java.util.List;
                class A {
                    int count;
                    int f(List<String> items) {
                        int x;
                        if (items.isEmpty()) { x = 0; } else { x = items.size(); }
                        long wide = x;
                        double d = wide;
                        return x + count + (int) d;
                    }
                }
                """;
        Run r = run(ok);
        assertEquals(List.of(), r.defects());
        assertEquals(List.of(), r.limitations());
    }

    @Test
    void missingExternalTypeIsALimitationNotADefect() {
        Run r = run("import org.example.Missing;\n\nclass A {\n    Missing m = new Missing();\n}\n");
        assertEquals(List.of(), r.defects());
        assertEquals(List.of("FLOW_ANALYSIS_SKIPPED", "UNRESOLVED_CONTEXT"), r.limitations());
    }

    @Test
    void staticUseOfAMissingImportIsNotAnUndefinedVariable() {
        Run r = run("import org.example.Util;\n\nclass A {\n    int f() { return Util.count() + Util.MAX; }\n}\n");
        assertEquals(List.of(), r.defects());
        assertTrue(r.limitations().contains("UNRESOLVED_CONTEXT"), r.limitations().toString());
    }

    @Test
    void wildcardImportQualifiersAreUncertainButRealUndefinedVariablesStillReported() {
        Run r = run("import org.example.*;\n\nclass A {\n    int f() { return Helper.MAX + y; }\n}\n");
        assertEquals(List.of("VAR-02"), r.ruleIds());
        assertEquals(new SourceLocation(4, 35, 4, 36), r.defects().get(0).location());
        assertTrue(r.limitations().contains("UNRESOLVED_CONTEXT"), r.limitations().toString());
    }

    @Test
    void staticFieldImportFromMissingClassIsNotReported() {
        Run r = run("import static org.example.Config.LIMIT;\n\nclass A {\n    int f() { return LIMIT; }\n}\n");
        assertEquals(List.of(), r.defects().stream().filter(d -> d.ruleId().equals("VAR-02")).toList());
    }

    @Test
    void unknownClassWithoutImportIsNotAnUndefinedVariable() {
        assertEquals(List.of(), run("class A { Foo f; }\n").ruleIds());
    }

    @Test
    void qualifierWithoutUnresolvedImportIsStillReported() {
        assertEquals(List.of("VAR-02"), run("class A { int f() { return missing.length(); } }\n").ruleIds());
    }

    @Test
    void syntaxErrorsSkipVariableChecksAndAreNotDuplicated() {
        Run r = run("class A { int f() { int x = 1 return y; } }\n");
        assertEquals(List.of("SYN-01"), r.ruleIds());
        assertEquals(List.of("SEMANTIC_ANALYSIS_SKIPPED"), r.limitations());
        assertEquals(List.of("SYN-03"), run("class A { void m() { int x = 1; int x = 2; } }\n").ruleIds());
    }

    @Test
    void eachFindingCarriesCatalogMetadataAndJavacMessage() {
        Defect d = run("class A { int f() { int x; return x; } }\n").defects().get(0);
        assertEquals("Uninitialized variable", d.title());
        assertTrue(d.description().contains("might not have been initialized"), d.description());
        assertTrue(d.suggestedFix() != null && !d.suggestedFix().isBlank());
    }
}
