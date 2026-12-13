package com.codeguard.core.ast;

import com.codeguard.core.contract.Limitation;
import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParserConfiguration.LanguageLevel;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.symbolsolver.JavaSymbolSolver;
import com.github.javaparser.symbolsolver.resolution.typesolvers.ReflectionTypeSolver;
import java.lang.module.ModuleDescriptor;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Parses the submitted file once per request (D-009) with Java 21 syntax and attaches a symbol
 * solver that sees only the submitted file and the exported packages of the running JDK (D-029, D-049): no application
 * classpath, no dependency downloads, no network code path, no class initialization.
 */
public final class AstParser {
    /** The source could not be fully parsed; AST-based rules skip. Syntax findings come from javac rules. */
    public static final String AST_UNAVAILABLE = "AST_UNAVAILABLE";
    /** Contract v1 code: the file imports or references types outside the submitted file and the JDK. */
    public static final String UNRESOLVED_CONTEXT = "UNRESOLVED_CONTEXT";

    /** Unqualified exports of the running JDK's own modules (boot/platform loader): java.*, javax.*, org.w3c.dom, jdk.jfr, ... */
    private static final Set<String> JDK_PACKAGES = ModuleLayer.boot().modules().stream()
            .filter(m -> m.getClassLoader() == null || m.getClassLoader() == ClassLoader.getPlatformClassLoader())
            .flatMap(m -> m.getDescriptor().exports().stream().filter(e -> !e.isQualified()))
            .map(ModuleDescriptor.Exports::source)
            .collect(Collectors.toUnmodifiableSet());

    // Application classes and non-exported JDK internals never pass the filter. Shared so JavaParserFacade's per-solver cache stays bounded.
    private static final ReflectionTypeSolver JDK_ONLY = new ReflectionTypeSolver(AstParser::isJdkTypeName);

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
        boolean external = unit.getImports().stream().anyMatch(i -> !isJdk(i))
                // Outermost type references only: the scope of `java.util.List` is a package, not a type.
                || unit.findAll(ClassOrInterfaceType.class, t -> !(t.getParentNode().orElse(null) instanceof ClassOrInterfaceType))
                        .stream().anyMatch(t -> SymbolResolver.attempt(t::resolve).isEmpty());
        if (external) {
            limitations.add(new Limitation(UNRESOLVED_CONTEXT,
                    "The code refers to types outside the submitted file and the standard JDK; symbols from them are not resolved."));
        }
        return new ParsedSource(unit, limitations);
    }

    static boolean isJdkTypeName(String name) {
        for (int dot = name.lastIndexOf('.'); dot > 0; dot = name.lastIndexOf('.', dot - 1)) {
            if (JDK_PACKAGES.contains(name.substring(0, dot))) {
                return true;
            }
        }
        return false;
    }

    private static boolean isJdk(ImportDeclaration i) {
        String name = i.getNameAsString();
        if (i.isAsterisk() && !i.isStatic()) {
            return JDK_PACKAGES.contains(name);
        }
        // Single-type or static import: name (or its declaring type for static members) must resolve in the JDK.
        String type = i.isStatic() && !i.isAsterisk() ? name.substring(0, Math.max(0, name.lastIndexOf('.'))) : name;
        return JDK_ONLY.tryToSolveType(type).isSolved();
    }
}
