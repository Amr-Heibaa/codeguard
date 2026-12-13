package com.codeguard.core.ast;

import com.codeguard.core.contract.Limitation;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParserConfiguration.LanguageLevel;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.symbolsolver.JavaSymbolSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;
import java.util.ArrayList;
import java.util.List;

/**
 * Parses the submitted file once per request (D-009) with Java 21 syntax and attaches a symbol
 * solver that sees only the submitted file and the standard JDK (D-029, D-049): no application
 * classpath, no dependency downloads, no network, no class initialization.
 */
public final class AstParser {
    /** The source could not be fully parsed; AST-based rules skip. Syntax findings come from javac rules. */
    public static final String AST_UNAVAILABLE = "AST_UNAVAILABLE";
    /** Contract v1 code: the file imports types outside the submitted file and the JDK. */
    public static final String UNRESOLVED_CONTEXT = "UNRESOLVED_CONTEXT";

    // jreOnly=true: resolves only java.* / javax.* through the JVM; shared so JavaParserFacade's per-solver cache stays bounded.
    private static final ReflectionTypeSolver JDK_ONLY = new ReflectionTypeSolver(true);

    private AstParser() {}

    public static ParsedSource parse(String sourceCode) {
        ParserConfiguration config = new ParserConfiguration()
                .setLanguageLevel(LanguageLevel.JAVA_21)
                .setStoreTokens(true)
                .setSymbolResolver(new JavaSymbolSolver(JDK_ONLY));
        ParseResult<CompilationUnit> result = new JavaParser(config).parse(sourceCode);

        if (!result.isSuccessful() || result.getResult().isEmpty()) {
            // Messages never echo submitted source.
            return new ParsedSource(null, List.of(new Limitation(AST_UNAVAILABLE,
                    "The source could not be fully parsed (" + result.getProblems().size()
                            + " problem(s)); AST-based rules were skipped. Syntax errors are reported by compiler rules.")));
        }

        CompilationUnit unit = result.getResult().get();
        List<Limitation> limitations = new ArrayList<>();
        long external = unit.getImports().stream().filter(i -> !isJdk(i)).count();
        if (external > 0) {
            limitations.add(new Limitation(UNRESOLVED_CONTEXT, external
                    + " import(s) refer to code outside the submitted file and the standard JDK; symbols from them are not resolved."));
        }
        return new ParsedSource(unit, limitations);
    }

    private static boolean isJdk(ImportDeclaration i) {
        String name = i.getNameAsString();
        if (i.isAsterisk() && !i.isStatic()) {
            // On-demand import names a package, which is not a type; the JDK-only solver owns java.* and javax.*.
            return name.startsWith("java.") || name.startsWith("javax.");
        }
        // Single-type or static import: name (or its declaring type for static members) must resolve in the JDK.
        String type = i.isStatic() && !i.isAsterisk() ? name.substring(0, Math.max(0, name.lastIndexOf('.'))) : name;
        return JDK_ONLY.tryToSolveType(type).isSolved();
    }
}
