package com.codeguard.core.ast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.contract.Limitation;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import java.io.IOException;
import java.net.Proxy;
import java.net.ProxySelector;
import java.net.SocketAddress;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** CG-23 boundaries: JDK-only resolution, no proxy-aware network lookups, honest limitations. */
class AstBoundaryTest {

    private static List<String> codes(ParsedSource p) {
        return p.limitations().stream().map(Limitation::code).toList();
    }

    private static NameExpr use(CompilationUnit cu, String method, String name) {
        return cu.findFirst(MethodDeclaration.class, m -> m.getNameAsString().equals(method)).orElseThrow()
                .findFirst(NameExpr.class, n -> n.getNameAsString().equals(name)).orElseThrow();
    }

    @Test
    void exportedJdkPackagesOutsideJavaAndJavaxResolve() {
        ParsedSource parsed = AstParser.parse("""
                import org.w3c.dom.Document;
                import org.xml.sax.InputSource;
                import com.sun.net.httpserver.HttpServer;
                import jdk.jfr.Event;
                class Probe {
                    Object read(Document doc, InputSource in, HttpServer server) { return doc; }
                }
                """);
        assertEquals(List.of(), codes(parsed));
        NameExpr doc = use(parsed.compilationUnit().orElseThrow(), "read", "doc");
        assertEquals("org.w3c.dom.Document", SymbolResolver.typeOf(doc).orElseThrow().describe());
    }

    @Test
    void nonExportedJdkInternalsAreNotResolvable() {
        assertEquals(List.of(AstParser.UNRESOLVED_CONTEXT), codes(AstParser.parse("""
                import jdk.internal.misc.Unsafe;
                class Probe { Unsafe u; }
                """)));
    }

    @Test
    void unimportedExternalTypesAreDisclosed() {
        // Same-package type and fully qualified external type: no import, still outside file + JDK.
        assertEquals(List.of(AstParser.UNRESOLVED_CONTEXT), codes(AstParser.parse("""
                class Probe { Helper h; org.example.Thing t; }
                """)));
    }

    @Test
    void typesDeclaredInTheFileAndGenericsAreNotExternal() {
        assertEquals(List.of(), codes(AstParser.parse("""
                import java.util.List;
                class Probe<T> {
                    static class Inner {}
                    Inner i; List<T> items; Probe<String> self; Thread.State state; java.util.Map.Entry<String, T> e;
                    @Override public String toString() { return new java.lang.StringBuilder().toString(); }
                    <R extends Comparable<R>> R max(R a) { return a; }
                }
                """)));
    }

    @Test
    void unresolvedSymbolsAreEmptyNotGuessed() {
        ParsedSource parsed = AstParser.parse("""
                class Probe { int m() { return undefinedVar + unknownCall(); } }
                """);
        // Undeclared names are compiler-owned (cant.resolve -> VAR-02), not a context limitation.
        assertEquals(List.of(), codes(parsed));
        CompilationUnit cu = parsed.compilationUnit().orElseThrow();
        NameExpr undefined = use(cu, "m", "undefinedVar");
        assertTrue(SymbolResolver.declarationOf(undefined).isEmpty());
        assertTrue(SymbolResolver.typeOf(undefined).isEmpty());
        assertTrue(SymbolResolver.typeOf(cu.findFirst(MethodCallExpr.class).orElseThrow()).isEmpty());
    }

    @Test
    void noProxySelectorLookupsDuringParseAndResolution() throws IOException {
        List<URI> requests = new ArrayList<>();
        ProxySelector original = ProxySelector.getDefault();
        ProxySelector.setDefault(new ProxySelector() {
            @Override public List<Proxy> select(URI uri) { requests.add(uri); return List.of(Proxy.NO_PROXY); }
            @Override public void connectFailed(URI uri, SocketAddress sa, IOException e) {}
        });
        try {
            ParsedSource parsed = AstParser.parse("""
                    import org.example.missing.Widget;
                    import java.util.List;
                    class Probe { Object m(Widget w, List<String> l) { return l.get(0).length() + w.hashCode(); } }
                    """);
            CompilationUnit cu = parsed.compilationUnit().orElseThrow();
            cu.findAll(NameExpr.class).forEach(n -> { SymbolResolver.declarationOf(n); SymbolResolver.typeOf(n); });
            cu.findAll(MethodCallExpr.class).forEach(SymbolResolver::typeOf);
        } finally {
            ProxySelector.setDefault(original);
        }
        assertEquals(List.of(), requests, "proxy-aware connections (URL, java.net.Socket) consult the default ProxySelector; DNS/UDP/NIO are not observed");
    }
}
