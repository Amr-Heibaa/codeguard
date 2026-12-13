package com.codeguard.core.ast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.SourceLocation;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.Expression;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.SimpleName;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AstParserTest {

    private static String fixture(String name) throws IOException {
        try (InputStream in = AstParserTest.class.getResourceAsStream("/ast/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static CompilationUnit unit(String name) throws IOException {
        ParsedSource parsed = AstParser.parse(fixture(name));
        assertEquals(List.of(), parsed.limitations(), name);
        return parsed.compilationUnit().orElseThrow();
    }

    private static List<NameExpr> uses(CompilationUnit cu, String method, String name) {
        MethodDeclaration m = cu.findFirst(MethodDeclaration.class, d -> d.getNameAsString().equals(method)).orElseThrow();
        return m.findAll(NameExpr.class, n -> n.getNameAsString().equals(name));
    }

    @Test
    void validJava21SourceParsesWithTokensAndNoLimitations() throws IOException {
        ParsedSource parsed = AstParser.parse(fixture("Valid.java"));
        assertTrue(parsed.isComplete());
        assertEquals(List.of(), parsed.limitations());
        CompilationUnit cu = parsed.compilationUnit().orElseThrow();
        assertTrue(cu.getTokenRange().isPresent(), "tokens are stored");
        assertTrue(cu.findFirst(com.github.javaparser.ast.body.RecordDeclaration.class).isPresent());
    }

    @Test
    void malformedSourceNeverThrowsAndHidesTheRecoveredTree() {
        ParsedSource parsed = AstParser.parse("class Broken { void m() { int x = ; } ");
        assertFalse(parsed.isComplete());
        assertTrue(parsed.compilationUnit().isEmpty(), "rules never see a guessed tree");
        assertEquals(List.of(AstParser.AST_UNAVAILABLE), parsed.limitations().stream().map(Limitation::code).toList());
    }

    @Test
    void garbageSourceIsExplicitNotAnException() {
        ParsedSource parsed = AstParser.parse("@@@ ###");
        assertFalse(parsed.isComplete());
        assertEquals(List.of(AstParser.AST_UNAVAILABLE), parsed.limitations().stream().map(Limitation::code).toList());
    }

    @Test
    void sameNamedVariablesResolveByScopeAndShadowing() throws IOException {
        CompilationUnit cu = unit("Scopes.java");

        NameExpr param = uses(cu, "shadowedByParameter", "x").get(0);
        assertInstanceOf(Parameter.class, SymbolResolver.declarationOf(param).orElseThrow());

        NameExpr field = uses(cu, "readsField", "x").get(0);
        assertInstanceOf(FieldDeclaration.class, SymbolResolver.declarationOf(field).orElseThrow().getParentNode().orElseThrow());

        NameExpr local = uses(cu, "shadowedByLocal", "x").get(0);
        Node localDecl = SymbolResolver.declarationOf(local).orElseThrow();
        assertInstanceOf(VariableDeclarator.class, localDecl);
        assertEquals("long", ((VariableDeclarator) localDecl).getTypeAsString());

        List<NameExpr> siblings = uses(cu, "siblingBlocks", "y");
        Node first = SymbolResolver.declarationOf(siblings.get(0)).orElseThrow();
        Node second = SymbolResolver.declarationOf(siblings.get(1)).orElseThrow();
        assertNotSame(first, second, "same name in sibling blocks resolves to different declarations");
        assertEquals("int", ((VariableDeclarator) first).getTypeAsString());
        assertEquals("String", ((VariableDeclarator) second).getTypeAsString());

        NameExpr lambdaParam = uses(cu, "lambdaShadowsField", "x").get(0);
        assertSame(lambdaParam.findAncestor(com.github.javaparser.ast.expr.LambdaExpr.class).orElseThrow().getParameter(0),
                SymbolResolver.declarationOf(lambdaParam).orElseThrow());
    }

    @Test
    void jdkTypesResolve() throws IOException {
        CompilationUnit cu = unit("Scopes.java");
        Expression list = uses(cu, "usesJdk", "names").get(0);
        assertEquals("java.util.List<java.lang.String>", SymbolResolver.typeOf(list).orElseThrow().describe());
    }

    @Test
    void missingExternalClassIsALimitationAndResolvesToEmpty() throws IOException {
        ParsedSource parsed = AstParser.parse(fixture("External.java"));
        assertTrue(parsed.isComplete(), "unresolved context does not block the AST");
        assertEquals(List.of(AstParser.UNRESOLVED_CONTEXT), parsed.limitations().stream().map(Limitation::code).toList());
        CompilationUnit cu = parsed.compilationUnit().orElseThrow();
        NameExpr widget = uses(cu, "run", "widget").get(0);
        assertTrue(SymbolResolver.typeOf(widget).isEmpty(), "external type is unknown, never guessed");
        assertInstanceOf(Parameter.class, SymbolResolver.declarationOf(widget).orElseThrow(), "local scope still works");
    }

    @Test
    void applicationClasspathIsNotVisibleToTheResolver() {
        // Classes on the analyzer's own classpath (CodeGuard, JUnit) must not resolve: JDK + submitted file only.
        ParsedSource parsed = AstParser.parse("""
                import com.codeguard.core.contract.Defect;
                import org.junit.jupiter.api.Test;
                class Probe { Defect d; Object read() { return d; } }
                """);
        assertEquals(List.of(AstParser.UNRESOLVED_CONTEXT), parsed.limitations().stream().map(Limitation::code).toList());
        NameExpr d = uses(parsed.compilationUnit().orElseThrow(), "read", "d").get(0);
        assertTrue(SymbolResolver.typeOf(d).isEmpty());
    }

    @Test
    void locationsAreOneBasedUtf16WithExclusiveEnd() {
        CompilationUnit cu = AstParser.parse("class A {\n  String s = \"😀\"; int count;\n}\n")
                .compilationUnit().orElseThrow();
        SimpleName count = cu.findFirst(SimpleName.class, n -> n.asString().equals("count")).orElseThrow();
        // Line 2: 2 spaces + `String s = "` (12) + surrogate pair (2 UTF-16 units) + `"; int ` (7) => `count` at column 24.
        assertEquals(new SourceLocation(2, 24, 2, 29), SourceLocations.of(count));
        assertNull(SourceLocations.of(new NameExpr("synthetic")), "no range means null, never invented");
    }

    @Test
    void sharedContextParsesOnceAndExposesTheSameTree() {
        AnalysisContext ctx = SharedAnalysisContext.of("A.java", "class A { int x; }", List.of());
        assertSame(ctx.ast(), ctx.ast());
        Optional<CompilationUnit> cu = ctx.ast().compilationUnit();
        assertSame(cu.orElseThrow(), ctx.ast().compilationUnit().orElseThrow());
        assertEquals("A.java", ctx.fileName());
    }
}
