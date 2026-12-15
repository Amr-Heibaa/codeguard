package com.codeguard.core.rules;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RequestValidator;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.codeguard.core.contract.SourceLocation;
import com.github.javaparser.JavaToken;
import com.github.javaparser.Range;
import com.github.javaparser.TokenRange;
import com.github.javaparser.ast.CompilationUnit;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * QUAL-01 (FR-024): identical runs of at least {@value #MIN_TOKENS} consecutive lexical tokens in two places that
 * do not overlap. Whitespace and comments are ignored. Renamed or semantically similar code is not a match.
 *
 * <p>One left-to-right pass over the shared token stream: each window of {@value #MIN_TOKENS} tokens is looked up
 * among the earlier windows, the longest match is reported at the later copy, and the scan resumes after it, so
 * findings never overlap. Algorithm notes: docs/architecture/RULE_CATALOG.md.
 */
public final class DuplicateCodeRule implements AnalysisRule {
    public static final String ID = "QUAL-01";
    static final int MIN_TOKENS = 30;

    // shortcut: bounds the copies compared per window. No accepted source holds more separate copies than this; only
    // a window overlapping itself (a run like 0,0,0,...) can exceed it, and then one block may be reported in parts.
    // Use a suffix automaton if that ever matters.
    private static final int MAX_CANDIDATES = RequestValidator.MAX_SOURCE_BYTES / MIN_TOKENS;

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
        TokenRange stream = context.ast().compilationUnit().flatMap(CompilationUnit::getTokenRange)
                .orElseThrow(() -> new RuleSkippedException("Source could not be parsed"));
        List<Range> ranges = new ArrayList<>();
        int[] tokens = tokenIds(stream, ranges);

        List<Defect> defects = new ArrayList<>();
        // IntBuffer hashes and compares by content, so a hash collision can never produce a match.
        Map<IntBuffer, List<Integer>> windows = new HashMap<>();
        int resumeAt = 0;
        for (int start = 0; start + MIN_TOKENS <= tokens.length; start++) {
            List<Integer> earlier = windows.computeIfAbsent(
                    IntBuffer.wrap(tokens, start, MIN_TOKENS), window -> new ArrayList<>(1));
            if (start >= resumeAt) {
                int original = 0;
                int length = 0;
                for (int candidate : earlier) {
                    int limit = Math.min(start - candidate, tokens.length - start);
                    if (limit <= length) {
                        break; // Later candidates are closer to start, so their limit is no higher.
                    }
                    if (tokens[candidate + length] != tokens[start + length]) {
                        continue; // Cannot beat the current best.
                    }
                    int matched = matchLength(tokens, candidate, start, limit);
                    if (matched > length) {
                        original = candidate;
                        length = matched;
                    }
                }
                if (length >= MIN_TOKENS) {
                    defects.add(defect(context, defects.size() + 1, length,
                            location(ranges, original, length), location(ranges, start, length)));
                    resumeAt = start + length;
                }
            }
            if (earlier.size() < MAX_CANDIDATES) {
                earlier.add(start);
            }
        }
        return List.copyOf(defects);
    }

    /** One number per distinct token text, in source order without whitespace and comments. */
    private static int[] tokenIds(TokenRange stream, List<Range> ranges) {
        Map<String, Integer> ids = new HashMap<>();
        List<Integer> tokens = new ArrayList<>();
        for (JavaToken token : stream) {
            if (token.getCategory().isWhitespaceOrComment() || token.getRange().isEmpty()) {
                continue;
            }
            tokens.add(ids.computeIfAbsent(token.getText(), text -> ids.size()));
            ranges.add(token.getRange().get());
        }
        return tokens.stream().mapToInt(Integer::intValue).toArray();
    }

    private static int matchLength(int[] tokens, int earlier, int later, int limit) {
        int length = 0;
        while (length < limit && tokens[earlier + length] == tokens[later + length]) {
            length++;
        }
        return length;
    }

    /** JavaParser ranges have an inclusive end; contract locations have an exclusive one. */
    private static SourceLocation location(List<Range> ranges, int first, int length) {
        Range begin = ranges.get(first);
        Range end = ranges.get(first + length - 1);
        return new SourceLocation(begin.begin.line, begin.begin.column, end.end.line, end.end.column + 1);
    }

    private static Defect defect(
            AnalysisContext context, int number, int length, SourceLocation original, SourceLocation copy) {
        return new Defect(ID + "-" + number, ID, Category.QUALITY, Severity.MEDIUM, Confidence.DEFINITE,
                "Duplicate code block",
                "The " + length + " consecutive tokens at " + text(copy) + " are identical to those at " + text(original)
                        + " (line:column, end exclusive), ignoring whitespace and comments."
                        + " Renamed or semantically similar copies are not detected.",
                context.fileName(), copy,
                "Extract the repeated code into one shared method or constant and use it in both places.");
    }

    private static String text(SourceLocation at) {
        return at.startLine() + ":" + at.startColumn() + "-" + at.endLine() + ":" + at.endColumn();
    }
}
