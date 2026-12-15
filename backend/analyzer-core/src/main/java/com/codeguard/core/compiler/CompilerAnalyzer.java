package com.codeguard.core.compiler;

import com.codeguard.core.contract.CompilerDiagnostic;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.SourceLocation;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.util.JavacTask;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileManager;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

/**
 * Runs javac in memory over one source file and captures its diagnostics once per request (CG-16).
 *
 * <p>Parse and attribution/flow only ({@code JavacTask.parse/analyze}); {@code generate} is never
 * called and the file manager refuses any output, so no bytecode is produced or run (D-018). The
 * submitted code sees only the Java 21 platform ({@code --release 21}): class, source and processor
 * paths are empty, so the worker's own classpath is not visible. When parsing fails, semantic
 * analysis is skipped (its diagnostics would be cascades) and disclosed as a limitation.
 */
public final class CompilerAnalyzer {
    /** Limitation code: parse errors, so the semantic pass did not run. */
    public static final String SEMANTIC_ANALYSIS_SKIPPED = "SEMANTIC_ANALYSIS_SKIPPED";
    /** Limitation code: the flow pass did not run, or did not reach every class. */
    public static final String FLOW_ANALYSIS_SKIPPED = "FLOW_ANALYSIS_SKIPPED";
    static final List<String> OPTIONS = List.of("--release", "21", "-proc:none", "-implicit:none", "-Xlint:none");

    /** Diagnostics in javac order (duplicates removed) and the limitations they imply. */
    public record Output(List<CompilerDiagnostic> diagnostics, List<Limitation> limitations) {
        public Output {
            diagnostics = List.copyOf(diagnostics);
            limitations = List.copyOf(limitations);
        }
    }

    private CompilerAnalyzer() {}

    /** {@code fileName} must already be validated (plain identifier + .java, see RequestValidator). */
    public static Output analyze(String fileName, String sourceCode) {
        JavaCompiler javac = ToolProvider.getSystemJavaCompiler();
        if (javac == null) {
            throw new IllegalStateException("No system Java compiler: run on a JDK, not a JRE");
        }
        var collector = new DiagnosticCollector<JavaFileObject>();
        boolean parseFailed;
        int topLevelTypes = 0;
        try (StandardJavaFileManager std = javac.getStandardFileManager(collector, Locale.ROOT, StandardCharsets.UTF_8)) {
            std.setLocation(StandardLocation.CLASS_PATH, List.of());
            std.setLocation(StandardLocation.SOURCE_PATH, List.of());
            std.setLocation(StandardLocation.ANNOTATION_PROCESSOR_PATH, List.of());
            var task = (JavacTask) javac.getTask(null, new NoOutput(std), collector, OPTIONS, null,
                    List.of(new Source(fileName, sourceCode)));
            for (CompilationUnitTree unit : task.parse()) {
                topLevelTypes += unit.getTypeDecls().size();
            }
            parseFailed = hasError(collector.getDiagnostics());
            if (!parseFailed) {
                task.analyze();
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }

        List<CompilerDiagnostic> diagnostics = collector.getDiagnostics().stream()
                .map(d -> new CompilerDiagnostic(d.getCode(), d.getKind(), d.getMessage(Locale.ROOT), location(d, sourceCode)))
                .distinct()
                .toList();
        return new Output(diagnostics, limitations(diagnostics, parseFailed, topLevelTypes));
    }

    private static boolean hasError(List<? extends Diagnostic<?>> diagnostics) {
        return diagnostics.stream().anyMatch(d -> d.getKind() == Diagnostic.Kind.ERROR);
    }

    private static List<Limitation> limitations(List<CompilerDiagnostic> diagnostics, boolean parseFailed, int topLevelTypes) {
        List<Limitation> out = new ArrayList<>();
        if (parseFailed) {
            out.add(new Limitation(SEMANTIC_ANALYSIS_SKIPPED,
                    "Syntax errors stopped compiler semantic checks; variable and logic compiler checks did not run."));
        } else if (flowIncomplete(diagnostics, topLevelTypes)) {
            out.add(new Limitation(FLOW_ANALYSIS_SKIPPED,
                    "Compiler errors stopped the data-flow checks (uninitialized variables, unreachable code, missing return); fix them and analyze again."));
        }
        Set<String> unmapped = new TreeSet<>();
        boolean unresolved = false;
        for (CompilerDiagnostic d : diagnostics) {
            if (d.kind() != Diagnostic.Kind.ERROR) continue;
            if (DiagnosticOwnership.UNRESOLVED_CONTEXT.contains(d.code())) {
                unresolved = true;
            } else if (DiagnosticOwnership.ownerOf(d.code()).isEmpty()) {
                unmapped.add(d.code());
            }
        }
        if (unresolved) {
            out.add(new Limitation("UNRESOLVED_CONTEXT",
                    "Some imported packages or types are not available; code depending on them was not fully checked."));
        }
        if (!unmapped.isEmpty()) {
            out.add(new Limitation("UNMAPPED_COMPILER_DIAGNOSTIC",
                    "Compiler errors not covered by a rule: " + String.join(", ", unmapped)));
        }
        return out;
    }

    /** javac skips flow after any attribution error, and stops it after the first top-level class with a flow error. */
    private static boolean flowIncomplete(List<CompilerDiagnostic> diagnostics, int topLevelTypes) {
        return diagnostics.stream().filter(d -> d.kind() == Diagnostic.Kind.ERROR)
                .anyMatch(d -> topLevelTypes > 1 || !DiagnosticOwnership.FLOW_CODES.contains(d.code()));
    }

    /** Contract location from javac char offsets (UTF-16 units, so no tab expansion); null when unknown. */
    static SourceLocation location(Diagnostic<?> d, String source) {
        long start = d.getStartPosition() != Diagnostic.NOPOS ? d.getStartPosition() : d.getPosition();
        if (start == Diagnostic.NOPOS) {
            return null;
        }
        long end = Math.max(start, d.getEndPosition());
        int[] s = lineColumn(source, start);
        int[] e = lineColumn(source, end);
        return new SourceLocation(s[0], s[1], e[0], e[1]);
    }

    /** 1-based line and column of a char offset; \n, \r and \r\n each end one line (as javac). */
    static int[] lineColumn(String source, long offset) {
        int limit = (int) Math.min(offset, source.length());
        int line = 1;
        int lineStart = 0;
        for (int i = 0; i < limit; i++) {
            char c = source.charAt(i);
            if (c == '\n' || (c == '\r' && (i + 1 >= source.length() || source.charAt(i + 1) != '\n'))) {
                line++;
                lineStart = i + 1;
            }
        }
        return new int[] {line, limit - lineStart + 1};
    }

    private static final class Source extends SimpleJavaFileObject {
        private final String code;

        Source(String fileName, String code) {
            super(URI.create("string:///" + fileName), Kind.SOURCE);
            // javac rejects a leading BOM as an illegal char; a same-length space keeps every offset.
            this.code = code.startsWith("﻿") ? " " + code.substring(1) : code;
        }

        @Override
        public CharSequence getCharContent(boolean ignoreEncodingErrors) {
            return code;
        }
    }

    /** Defense in depth: analysis never asks for output, and any request for it fails. */
    private static final class NoOutput extends ForwardingJavaFileManager<JavaFileManager> {
        NoOutput(JavaFileManager delegate) {
            super(delegate);
        }

        @Override
        public JavaFileObject getJavaFileForOutput(Location l, String c, JavaFileObject.Kind k, FileObject s) {
            throw new IllegalStateException("Compiler output is disabled");
        }

        @Override
        public FileObject getFileForOutput(Location l, String p, String r, FileObject s) {
            throw new IllegalStateException("Compiler output is disabled");
        }
    }
}
