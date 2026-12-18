package com.codeguard.core.rules;

import com.codeguard.core.ast.SourceLocations;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * LOG-03 (FR-019): {@code if} and {@code else} branches without code. A branch is empty when it holds nothing but
 * comments, {@code ;} and blocks that are empty themselves. A comment does not make an empty branch acceptable, not
 * even "intentionally empty": the rule does not interpret comment text. Exact scope: docs/architecture/RULE_CATALOG.md.
 */
public final class EmptyBranchRule implements AnalysisRule {
    public static final String ID = "LOG-03";

    @Override
    public String id() {
        return ID;
    }

    @Override
    public Category category() {
        return Category.LOGIC;
    }

    @Override
    public List<Defect> analyze(AnalysisContext context) {
        CompilationUnit cu = context.ast().compilationUnit()
                .orElseThrow(() -> new RuleSkippedException("Source could not be parsed"));
        List<Statement> empty = new ArrayList<>();
        for (IfStmt statement : cu.findAll(IfStmt.class)) {
            if (isEmpty(statement.getThenStmt())) {
                empty.add(statement.getThenStmt());
            }
            // An "else if" is an IfStmt, so never empty here; its own branches are checked when it is visited.
            statement.getElseStmt().filter(EmptyBranchRule::isEmpty).ifPresent(empty::add);
        }
        empty.sort(Node.NODE_BY_BEGIN_POSITION);

        List<Defect> defects = new ArrayList<>();
        for (Statement branch : empty) {
            defects.add(defect(context.fileName(), branch, defects.size() + 1));
        }
        return List.copyOf(defects);
    }

    private static boolean isEmpty(Statement statement) {
        return statement.isEmptyStmt()
                || statement instanceof BlockStmt block && block.getStatements().stream().allMatch(EmptyBranchRule::isEmpty);
    }

    private static Defect defect(String fileName, Statement branch, int ordinal) {
        IfStmt owner = (IfStmt) branch.getParentNode().orElseThrow();
        boolean isThen = owner.getThenStmt() == branch;
        String keyword = isThen ? "if" : "else";
        String content = branch.getAllContainedComments().isEmpty() ? "has no code" : "contains only comments";
        String fix;
        if (!isThen) {
            fix = "Add the missing logic, or remove the 'else'.";
        } else if (owner.getElseStmt().filter(other -> !isEmpty(other)).isPresent()) {
            fix = "Add the missing logic, or invert the condition and keep only the code of the 'else'.";
        } else {
            fix = "Add the missing logic, or remove the 'if'. Keep the condition's expression if it has side effects.";
        }
        return new Defect(ID + "-" + ordinal, ID, Category.LOGIC, Severity.MEDIUM, Confidence.DEFINITE,
                "Empty '" + keyword + "' branch",
                "This '" + keyword + "' branch " + content + ", so nothing happens when it is taken.",
                fileName, SourceLocations.of(branch), fix);
    }
}
