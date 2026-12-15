package com.codeguard.core.rules;

import com.codeguard.core.ast.SourceLocations;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.github.javaparser.JavaToken;
import com.github.javaparser.TokenRange;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.CompactConstructorDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.expr.SimpleName;
import com.github.javaparser.ast.stmt.BlockStmt;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * QUAL-05 (FR-028): methods and constructors with more than {@value #MAX_LINES} countable body lines.
 * A line counts when it holds a body token other than a comment or a brace; nested type members are
 * measured on their own. Measurement semantics: docs/architecture/RULE_CATALOG.md.
 */
public final class MethodLengthRule implements AnalysisRule {
    public static final String ID = "QUAL-05";
    static final int MAX_LINES = 50;

    private record Measured(String kind, SimpleName name, BlockStmt body) {}

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Category category() {
        return Category.QUALITY;
    }

    @Override
    public List<Defect> analyze(AnalysisContext context) {
        CompilationUnit cu = context.ast().compilationUnit()
                .orElseThrow(() -> new RuleSkippedException("Source could not be parsed"));
        List<Measured> methods = new ArrayList<>();
        cu.findAll(MethodDeclaration.class).forEach(method -> method.getBody()
                .ifPresent(body -> methods.add(new Measured("Method", method.getName(), body))));
        cu.findAll(ConstructorDeclaration.class).forEach(constructor ->
                methods.add(new Measured("Constructor", constructor.getName(), constructor.getBody())));
        cu.findAll(CompactConstructorDeclaration.class).forEach(constructor ->
                methods.add(new Measured("Constructor", constructor.getName(), constructor.getBody())));
        methods.sort(Comparator.comparing(Measured::name, Node.NODE_BY_BEGIN_POSITION));

        List<Defect> defects = new ArrayList<>();
        for (Measured method : methods) {
            int lines = countableLines(method.body());
            if (lines > MAX_LINES) {
                String name = method.kind() + " '" + method.name().asString() + "'";
                defects.add(new Defect(ID + "-" + (defects.size() + 1), ID, Category.QUALITY,
                        Severity.MEDIUM, Confidence.DEFINITE,
                        name + " is too long",
                        name + " has " + lines + " countable body lines; the limit is " + MAX_LINES
                                + ". Blank, comment-only and brace-only lines are not counted.",
                        context.fileName(), SourceLocations.of(method.name()),
                        "Extract cohesive parts of the body into smaller methods."));
            }
        }
        return List.copyOf(defects);
    }

    private static int countableLines(BlockStmt body) {
        TokenRange tokens = body.getTokenRange()
                .orElseThrow(() -> new IllegalStateException("Parsed body without tokens"));
        Map<JavaToken, JavaToken> nested = nestedDeclarations(body);
        Set<Integer> lines = new HashSet<>();
        JavaToken last = tokens.getEnd();
        for (JavaToken token = tokens.getBegin(); token != last; token = token.getNextToken().orElse(last)) {
            JavaToken nestedEnd = nested.get(token);
            if (nestedEnd != null) {
                token = nestedEnd;
            } else if (isCountable(token)) {
                // A text block is one token on several lines, some of them possibly blank.
                int line = token.getRange().orElseThrow().begin.line;
                for (String text : token.getText().split("\\r\\n|\\r|\\n", -1)) {
                    if (!text.isBlank()) {
                        lines.add(line);
                    }
                    line++;
                }
            }
        }
        return lines.size();
    }

    private static boolean isCountable(JavaToken token) {
        return !token.getCategory().isWhitespaceOrComment()
                && !token.getText().equals("{") && !token.getText().equals("}");
    }

    /** First to last token of each outermost declaration inside the body: local types and anonymous class members. */
    private static Map<JavaToken, JavaToken> nestedDeclarations(BlockStmt body) {
        Map<JavaToken, JavaToken> nested = new IdentityHashMap<>();
        Deque<Node> pending = new ArrayDeque<>(List.of(body));
        while (!pending.isEmpty()) {
            for (Node child : pending.pop().getChildNodes()) {
                if (child instanceof BodyDeclaration<?>) {
                    child.getTokenRange().ifPresent(range -> nested.put(range.getBegin(), range.getEnd()));
                } else {
                    pending.push(child);
                }
            }
        }
        return nested;
    }
}
