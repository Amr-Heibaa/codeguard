package com.codeguard.core.rules;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.codeguard.core.contract.SourceLocation;
import com.github.javaparser.TokenRange;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.nodeTypes.SwitchNode;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * QUAL-04 (FR-027): control structures (if, for, while, do, switch) nested more than {@value #MAX_DEPTH} deep.
 * Reports each structure that first exceeds the limit, not the ones inside it. Any declaration, such as a method
 * of an anonymous class, starts again at zero. Measurement semantics: docs/architecture/RULE_CATALOG.md.
 */
public final class NestingDepthRule implements AnalysisRule {
    public static final String ID = "QUAL-04";
    static final int MAX_DEPTH = 3;

    /** A node and the number of control structures around it, itself included. */
    private record Nested(Node node, int depth) {}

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
        List<Node> tooDeep = new ArrayList<>();
        // Own stack, not recursion: long else-if chains and expressions make very deep trees.
        Deque<Nested> pending = new ArrayDeque<>(List.of(new Nested(cu, 0)));
        while (!pending.isEmpty()) {
            Nested parent = pending.pop();
            for (Node child : parent.node().getChildNodes()) {
                int depth = parent.depth();
                if (child instanceof BodyDeclaration<?>) {
                    depth = 0;
                } else if (isControlStructure(child) && !isElseIf(parent.node(), child)) {
                    depth++;
                    if (depth == MAX_DEPTH + 1) {
                        tooDeep.add(child);
                    }
                }
                pending.push(new Nested(child, depth));
            }
        }
        tooDeep.sort(Node.NODE_BY_BEGIN_POSITION);

        List<Defect> defects = new ArrayList<>();
        for (Node node : tooDeep) {
            String keyword = node.getTokenRange().map(tokens -> tokens.getBegin().getText()).orElse("control");
            defects.add(new Defect(ID + "-" + (defects.size() + 1), ID, Category.QUALITY,
                    Severity.MEDIUM, Confidence.DEFINITE,
                    "Control structures are nested too deeply",
                    "This '" + keyword + "' is at nesting level " + (MAX_DEPTH + 1) + "; the limit is " + MAX_DEPTH
                            + ". Structures nested inside it are not reported separately.",
                    context.fileName(), keywordLocation(node),
                    "Use guard clauses or extract the inner logic into a method."));
        }
        return List.copyOf(defects);
    }

    private static boolean isControlStructure(Node node) {
        return node instanceof IfStmt || node instanceof ForStmt || node instanceof ForEachStmt
                || node instanceof WhileStmt || node instanceof DoStmt || node instanceof SwitchNode;
    }

    private static boolean isElseIf(Node parent, Node child) {
        return child instanceof IfStmt && parent instanceof IfStmt outer
                && outer.getElseStmt().filter(elseStmt -> elseStmt == child).isPresent();
    }

    /** The keyword only, so the editor does not highlight the whole block. */
    private static SourceLocation keywordLocation(Node node) {
        return node.getTokenRange().map(TokenRange::getBegin).flatMap(token -> token.getRange())
                .map(r -> new SourceLocation(r.begin.line, r.begin.column, r.end.line, r.end.column + 1))
                .orElse(null);
    }
}
