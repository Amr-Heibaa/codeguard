package com.codeguard.core.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.ast.SharedAnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.CompilerDiagnostic;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleInfo;
import com.codeguard.core.contract.SourceLocation;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import javax.tools.Diagnostic;
import org.junit.jupiter.api.Test;

class SyntaxRulesTest {

    private static List<Defect> run(String source) {
        var out = CompilerAnalyzer.analyze("A.java", source);
        var ctx = SharedAnalysisContext.of("A.java", source, out.diagnostics());
        return SyntaxRules.all().stream().flatMap(r -> r.analyze(ctx).stream()).toList();
    }

    private static List<String> ruleIds(List<Defect> defects) {
        return defects.stream().map(Defect::ruleId).toList();
    }

    @Test
    void ownershipMatchesContractAndCatalog() {
        Map<String, RuleInfo> catalog = RuleCatalog.V1.stream().collect(Collectors.toMap(RuleInfo::id, r -> r));
        DiagnosticOwnership.TABLE.forEach((code, ruleId) -> {
            assertTrue(code.startsWith("compiler.err."), code);
            assertTrue(catalog.containsKey(ruleId), ruleId);
        });
        assertEquals("SYN-01", DiagnosticOwnership.ownerOf("compiler.err.expected").orElseThrow());
        assertEquals("SYN-02", DiagnosticOwnership.ownerOf("compiler.err.unclosed.str.lit").orElseThrow());
        assertEquals("SYN-03", DiagnosticOwnership.ownerOf("compiler.err.invalid.meth.decl.ret.type.req").orElseThrow());
        assertEquals("VAR-02", DiagnosticOwnership.ownerOf("compiler.err.cant.resolve.location").orElseThrow());
        assertEquals("VAR-03", DiagnosticOwnership.ownerOf("compiler.err.var.might.not.have.been.initialized").orElseThrow());
        assertEquals("VAR-04", DiagnosticOwnership.ownerOf("compiler.err.prob.found.req").orElseThrow());
        assertEquals("LOG-01", DiagnosticOwnership.ownerOf("compiler.err.incomparable.types").orElseThrow());
        assertEquals("LOG-02", DiagnosticOwnership.ownerOf("compiler.err.unreachable.stmt").orElseThrow());
        assertEquals("LOG-05", DiagnosticOwnership.ownerOf("compiler.err.missing.ret.stmt").orElseThrow());
        assertTrue(DiagnosticOwnership.ownerOf("compiler.err.not.stmt").isEmpty());
    }

    @Test
    void syntaxRulesMatchCatalogMetadata() {
        assertEquals(List.of("SYN-01", "SYN-02", "SYN-03"), SyntaxRules.all().stream().map(AnalysisRule::id).toList());
        SyntaxRules.all().forEach(r -> assertEquals(Category.SYNTAX, r.category()));
    }

    @Test
    void missingSemicolonIsSyn01WithLocation() {
        List<Defect> defects = run("class A { void m() { int x = 1 } }\n");
        assertEquals(List.of("SYN-01"), ruleIds(defects));
        Defect d = defects.get(0);
        assertEquals(new SourceLocation(1, 31, 1, 31), d.location());
        assertEquals("A.java", d.fileName());
        assertTrue(d.description().contains("';' expected"), d.description());
    }

    @Test
    void unclosedBracketAndQuoteAreSyn02() {
        assertEquals(List.of("SYN-02"), ruleIds(run("class A { void m() { int x = 1; }\n")));
        assertTrue(ruleIds(run("class A { String s = \"abc; }\n")).stream().allMatch("SYN-02"::equals));
    }

    @Test
    void invalidDeclarationIsSyn03() {
        assertEquals(List.of("SYN-03"), ruleIds(run("class A { m() {} }\n")));
        assertEquals(List.of("SYN-03"), ruleIds(run("class A { void m() { int x = 1; int x = 2; } }\n")));
    }

    @Test
    void validAndSemanticOnlySourcesHaveNoSyntaxFindings() {
        assertEquals(List.of(), run("class A { int f() { return 1; } }\n"));
        assertEquals(List.of(), run("class A { int f() { return y; } }\n"));
    }

    @Test
    void sameCodeAtSameLocationIsReportedOnce() {
        var loc = new SourceLocation(1, 2, 1, 2);
        var dup = new CompilerDiagnostic("compiler.err.expected", Diagnostic.Kind.ERROR, "';' expected", loc);
        var other = new CompilerDiagnostic("compiler.err.expected", Diagnostic.Kind.ERROR, "')' expected",
                new SourceLocation(2, 1, 2, 1));
        var ctx = SharedAnalysisContext.of("A.java", "x", List.of(dup, dup, other));
        assertEquals(2, SyntaxRules.all().get(0).analyze(ctx).size());
    }

    @Test
    void nullLocationIsKeptNotInvented() {
        var d = new CompilerDiagnostic("compiler.err.premature.eof", Diagnostic.Kind.ERROR, "eof", null);
        var ctx = SharedAnalysisContext.of("A.java", "x", List.of(d));
        assertEquals(null, SyntaxRules.all().get(1).analyze(ctx).get(0).location());
    }
}
