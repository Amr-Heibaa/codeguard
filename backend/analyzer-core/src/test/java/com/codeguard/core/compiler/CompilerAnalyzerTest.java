package com.codeguard.core.compiler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.contract.CompilerDiagnostic;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.SourceLocation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import javax.tools.Diagnostic;
import org.junit.jupiter.api.Test;

class CompilerAnalyzerTest {

    private static List<String> codes(CompilerAnalyzer.Output out) {
        return out.diagnostics().stream().map(CompilerDiagnostic::code).toList();
    }

    private static List<String> limitationCodes(CompilerAnalyzer.Output out) {
        return out.limitations().stream().map(Limitation::code).toList();
    }

    @Test
    void validSourceHasNoErrorsAndNoLimitations() {
        var out = CompilerAnalyzer.analyze("Valid.java", "class Valid { int f() { return 1; } }\n");
        assertTrue(out.diagnostics().stream().noneMatch(d -> d.kind() == Diagnostic.Kind.ERROR), out.toString());
        assertEquals(List.of(), out.limitations());
    }

    @Test
    void missingSemicolonKeepsPosition() {
        var out = CompilerAnalyzer.analyze("A.java", "class A { void m() { int x = 1 } }\n");
        assertEquals(List.of("compiler.err.expected"), codes(out));
        CompilerDiagnostic d = out.diagnostics().get(0);
        assertEquals(Diagnostic.Kind.ERROR, d.kind());
        assertEquals(1, d.location().startLine());
        assertEquals(31, d.location().startColumn());
        assertFalse(d.message().isBlank());
    }

    @Test
    void missingBracketQuoteAndInvalidDeclarationAreDetected() {
        assertEquals(List.of("compiler.err.premature.eof"),
                codes(CompilerAnalyzer.analyze("A.java", "class A { void m() { int x = 1; }\n")));
        assertTrue(codes(CompilerAnalyzer.analyze("A.java", "class A { String s = \"abc; }\n"))
                .contains("compiler.err.unclosed.str.lit"));
        assertEquals(List.of("compiler.err.invalid.meth.decl.ret.type.req"),
                codes(CompilerAnalyzer.analyze("A.java", "class A { m() {} }\n")));
    }

    @Test
    void columnsAreUtf16UnitsNotTabExpanded() {
        // Tab and a surrogate pair before the error: javac's own column would expand the tab to 8.
        String src = "class A {\n\tString s = \"😀\"; int x = 1 }\n";
        CompilerDiagnostic d = CompilerAnalyzer.analyze("A.java", src).diagnostics().get(0);
        int offset = src.indexOf("1 }") + 1;
        int lineStart = src.indexOf('\n') + 1;
        assertEquals(new SourceLocation(2, offset - lineStart + 1, 2, offset - lineStart + 1), d.location());
    }

    @Test
    void leadingByteOrderMarkIsNotASyntaxErrorAndKeepsColumns() {
        var out = CompilerAnalyzer.analyze("A.java", "﻿class A { int x = 1 }\n");
        assertEquals(List.of("compiler.err.expected"), codes(out));
        assertEquals(21, out.diagnostics().get(0).location().startColumn());
    }

    @Test
    void crlfLineEndingsCountOnce() {
        var d = CompilerAnalyzer.analyze("A.java", "class A {\r\n void m() {\r\n int x = 1\r\n }\r\n}\r\n")
                .diagnostics().get(0);
        assertEquals(3, d.location().startLine());
        assertEquals(11, d.location().startColumn());
    }

    @Test
    void missingDependencyIsUnresolvedContextNotUnmapped() {
        var out = CompilerAnalyzer.analyze("A.java", "import org.example.Missing;\nclass A { Missing m; }\n");
        assertTrue(codes(out).contains("compiler.err.doesnt.exist"));
        assertEquals(List.of("FLOW_ANALYSIS_SKIPPED", "UNRESOLVED_CONTEXT"), limitationCodes(out));
    }

    @Test
    void semanticDiagnosticsAreHandedOffRaw() {
        var out = CompilerAnalyzer.analyze("A.java", "class A { int f() { return y; } }\n");
        assertEquals(List.of("compiler.err.cant.resolve.location"), codes(out));
        assertEquals(List.of("FLOW_ANALYSIS_SKIPPED"), limitationCodes(out));
    }

    @Test
    void parseErrorsSkipSemanticAnalysisWithLimitation() {
        var out = CompilerAnalyzer.analyze("A.java", "class A { void m() { int x = 1 } int f() { return y; } }\n");
        assertEquals(List.of("compiler.err.expected"), codes(out));
        assertEquals(List.of("SEMANTIC_ANALYSIS_SKIPPED"), limitationCodes(out));
    }

    @Test
    void unownedErrorBecomesUnmappedLimitation() {
        var out = CompilerAnalyzer.analyze("A.java", "class A { void m() { int x; x; } }\n");
        assertEquals(List.of("compiler.err.not.stmt"), codes(out));
        assertTrue(limitationCodes(out).contains("UNMAPPED_COMPILER_DIAGNOSTIC"));
    }

    @Test
    void neverWritesClassFiles() {
        var out = CompilerAnalyzer.analyze("NoOutputProbe.java",
                "public class NoOutputProbe { public static void main(String[] a) {} }\n");
        assertEquals(List.of(), out.limitations());
        assertFalse(Files.exists(Path.of("NoOutputProbe.class")));
        assertFalse(Files.exists(Path.of("target/classes/NoOutputProbe.class")));
    }

    @Test
    void workerClasspathIsNotVisibleToSubmittedCode() {
        // analyzer-core is on this JVM's classpath; submitted code must still not resolve it.
        var out = CompilerAnalyzer.analyze("A.java",
                "import com.codeguard.core.contract.RuleCatalog;\nclass A { Object o = RuleCatalog.V1; }\n");
        assertTrue(codes(out).contains("compiler.err.doesnt.exist"), out.toString());
    }
}
