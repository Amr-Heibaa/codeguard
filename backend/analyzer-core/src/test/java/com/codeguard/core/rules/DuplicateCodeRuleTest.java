package com.codeguard.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeout;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.ast.SharedAnalysisContext;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import com.codeguard.core.contract.SourceLocation;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class DuplicateCodeRuleTest {
    private static final Duration RULE_BUDGET = Duration.ofSeconds(2);
    private static final Duration WORST_CASE_BUDGET = Duration.ofSeconds(5); // half the worker limit
    private final DuplicateCodeRule rule = new DuplicateCodeRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    /** Exactly {@code tokens} tokens: {@code 1,2,3,...,} with a leading minus when the count is odd. */
    private static String block(int tokens) {
        return (tokens % 2 == 1 ? "-" : "") + numbers(1, tokens / 2);
    }

    private static String numbers(int first, int count) {
        return IntStream.range(first, first + count).mapToObj(i -> i + ",").collect(Collectors.joining());
    }

    /** One part per line from line 2; the parts are array elements, so they control the token stream exactly. */
    // Separators around copies use different operators ("901+", "902*"), so a match cannot grow past the block.
    private static String source(String... parts) {
        return "class C { int[] v = {\n" + String.join("\n", parts) + "\n}; }";
    }

    private static List<SourceLocation> locations(List<Defect> defects) {
        return defects.stream().map(Defect::location).toList();
    }

    @Test
    void identityMatchesFrozenCatalog() {
        assertEquals("QUAL-01", rule.id());
        assertEquals(Category.QUALITY, rule.category());
    }

    @Test
    void twentyNineTokensAreNotReported() {
        assertEquals(List.of(), analyze(source(block(29), "901,", block(29), "902")));
    }

    @Test
    void thirtyTokensAreReportedWithBothRanges() {
        List<Defect> defects = analyze(source(block(30), "901,", block(30), "902"));
        assertEquals(List.of(new SourceLocation(4, 1, 4, 37)), locations(defects));
        Defect defect = defects.get(0);
        assertEquals(Severity.MEDIUM, defect.severity());
        assertEquals(Confidence.DEFINITE, defect.confidence());
        assertTrue(defect.description().contains("30 consecutive tokens at 4:1-4:37"), defect.description());
        assertTrue(defect.description().contains("2:1-2:37"), defect.description());
        assertTrue(defect.description().contains("Renamed"), defect.description());
    }

    @Test
    void thirtyOneTokensAreOneMaximalBlock() {
        List<Defect> defects = analyze(source(block(31), "901,", block(31), "902"));
        assertEquals(List.of(new SourceLocation(4, 1, 4, 38)), locations(defects));
        assertTrue(defects.get(0).description().contains("31 consecutive tokens"));
    }

    @Test
    void commentsAndSpacingDoNotChangeTheMatch() {
        String spaced = block(30).replace(",", " /* c */ ,\t// 1,2,3\r\n ");
        List<Defect> defects = analyze(source(block(30), "901,", spaced, "902"));
        assertEquals(1, defects.size());
        assertTrue(defects.get(0).description().contains("30 consecutive tokens at 4:1-"));
        assertEquals(List.of(), analyze(source(block(28), "901,", block(28) + "/*" + block(60) + "*/", "902")));
    }

    @Test
    void overlappingRepetitionNeedsTwoSeparateThirtyTokenCopies() {
        assertEquals(List.of(), analyze(source("1,".repeat(29), "902")));
        assertEquals(List.of(new SourceLocation(2, 31, 2, 61)), locations(analyze(source("1,".repeat(30), "902"))));
    }

    @Test
    void distinctAndRenamedCodeIsNotReported() {
        assertEquals(List.of(), analyze(source(numbers(1, 500), "902")));
        assertEquals(List.of(), analyze("""
                class C {
                    int a(int[] xs) { int s = 0; for (int x : xs) { if (x > 0) { s += x; } } return s; }
                    int b(int[] ys) { int t = 0; for (int y : ys) { if (y > 0) { t += y; } } return t; }
                }
                """));
    }

    @Test
    void everyLaterCopyIsReportedOnceAgainstTheFirst() {
        List<Defect> defects = analyze(source(block(40), "901+", block(40), "902*", block(40), "903"));
        assertEquals(List.of(4, 6), defects.stream().map(d -> d.location().startLine()).toList());
        defects.forEach(d -> assertTrue(d.description().contains("2:1-2:"), d.description()));
    }

    @Test
    void longestEarlierCopyWins() {
        List<Defect> defects = analyze(source(block(30), "901+", block(50), "902*", block(50), "903"));
        assertEquals(List.of(4, 6), defects.stream().map(d -> d.location().startLine()).toList());
        assertTrue(defects.get(1).description().contains("50 consecutive tokens"));
        assertTrue(defects.get(1).description().contains("4:1-4:"));
    }

    @Test
    void maximalBlockIsReportedOnceAfterHundredsOfShorterCopies() {
        String shortCopies = IntStream.range(0, 2000)
                .mapToObj(i -> block(30) + (5000 + i) + (i % 2 == 0 ? "+" : "*")).collect(Collectors.joining("\n"));
        String longBlock = block(30) + numbers(1000, 25);
        List<Defect> defects = analyze(source(shortCopies, longBlock, "901/", longBlock, "902"));
        List<Defect> last = defects.stream().filter(d -> d.location().startLine() == 2004).toList();
        assertEquals(1, last.size());
        assertTrue(last.get(0).description().contains("80 consecutive tokens"), last.get(0).description());
        assertTrue(last.get(0).description().contains("2002:1-2002:"), last.get(0).description());
    }

    @Test
    void maximalBlockIsReportedOnceAfterALongSelfOverlappingRun() {
        String longBlock = "1,".repeat(15) + numbers(1000, 25);
        List<Defect> defects = analyze(source("1,".repeat(20_000), "900+", longBlock, "901/", longBlock, "902"));
        List<Defect> last = defects.stream().filter(d -> d.location().startLine() == 6).toList();
        assertEquals(1, last.size());
        assertTrue(last.get(0).description().contains("80 consecutive tokens"), last.get(0).description());
        assertTrue(last.get(0).description().contains("4:1-4:"), last.get(0).description());
    }

    @Test
    void separateDuplicateBlocksAreReportedSeparately() {
        String other = numbers(500, 20);
        List<Defect> defects = analyze(source(block(40), "901+", other, "902*", block(40), "903/", other, "904"));
        assertEquals(List.of(6, 8), defects.stream().map(d -> d.location().startLine()).toList());
    }

    @Test
    void equalHashesAreVerifiedTokenByToken() {
        // Number tokens 1..2000 get consecutive ids, so (5, 1500) and (966, 1499) two positions apart
        // give equal 31-based window hashes (961 + 31^2 * -1 = 0) for different tokens.
        String head = numbers(1, 13);
        String tail = numbers(30, 13);
        assertEquals(List.of(), analyze(source(numbers(1, 2000), "3001,",
                "-" + head + "5,1500," + tail, "3002,", "-" + head + "966,1499," + tail, "3003")));
    }

    @Test
    void sampleMethodsWithDifferentNamesAreReported() throws Exception {
        String source = Files.readString(Path.of("../../samples/maintainability/DuplicateCode.java"), StandardCharsets.UTF_8);
        List<Defect> defects = analyze(source);
        // From "(" after the method name to the method's closing brace.
        assertEquals(List.of(new SourceLocation(13, 21, 19, 6)), locations(defects));
        assertTrue(defects.get(0).description().contains("2:23-10:6"), defects.get(0).description());
    }

    @Test
    void smallSourcesHaveNoFindings() {
        assertEquals(List.of(), analyze(""));
        assertEquals(List.of(), analyze("class C {}"));
    }

    @Test
    void malformedInputIsSkipped() {
        assertThrows(RuleSkippedException.class, () -> analyze("class C { void run( { }"));
    }

    @Test
    void fiveThousandDistinctLinesStayWithinBudget() {
        String source = "class C {\n" + IntStream.range(0, 4998)
                .mapToObj(i -> "int f" + i + " = " + i + ";\n").collect(Collectors.joining()) + "}";
        assertEquals(5000, source.lines().count());
        assertEquals(List.of(), assertTimeout(RULE_BUDGET, () -> rule.analyze(context(source))));
    }

    @Test
    void fiveThousandLinesOfCopiedMethodsStayWithinBudget() {
        String body = " {\nint total = 0;\nfor (int value : values) {\nif (value > 0) {\ntotal += value;\n}\n}\nreturn total;\n}\n";
        String source = "class C {\n" + IntStream.range(0, 555)
                .mapToObj(i -> "int m" + i + "(int[] values)" + body).collect(Collectors.joining()) + "\n\n}";
        assertEquals(4999, source.lines().count());
        List<Defect> defects = assertTimeout(RULE_BUDGET, () -> rule.analyze(context(source)));
        assertEquals(554, defects.size());
    }

    @Test
    void worstCaseRepetitionAtTheSizeLimitIsBoundedAndStillCovered() {
        String line = "1,".repeat(12);
        String source = "class C { int[] v = {\n" + (line + "\n").repeat(4997) + "902\n}; }";
        assertEquals(5000, source.lines().count());
        AnalysisContext context = context(source);
        List<Defect> defects = assertTimeout(RULE_BUDGET, () -> rule.analyze(context));
        // Adjacent findings with no gaps: everything after the first 30 tokens is reported once.
        assertEquals(new SourceLocation(3, 7, 4, 13), defects.get(0).location());
        for (int i = 1; i < defects.size(); i++) {
            SourceLocation previous = defects.get(i - 1).location();
            SourceLocation current = defects.get(i).location();
            assertTrue(current.startLine() - previous.endLine() <= 1, "gap before finding " + i);
            assertTrue(current.startLine() > previous.endLine()
                    || current.startColumn() >= previous.endColumn(), "overlap at finding " + i);
        }
        assertEquals(4998, defects.get(defects.size() - 1).location().endLine());
        assertEquals(defects, rule.analyze(context));
    }

    @Test
    void manyNearMissCandidatesStayWithinBudget() {
        // Every later copy meets about 60,000 candidates in the run that match 30 tokens and then fail.
        String run = ";".repeat(30);
        String source = "class C { void m() {\n" + run + "x();;z();\n" + (run + run + "\n").repeat(1000)
                + "a=77777\n" + IntStream.range(0, 1400).mapToObj(i -> run + "x();;;a=" + i + "\n")
                        .collect(Collectors.joining()) + ";} }";
        AnalysisContext context = context(source);
        assertEquals(1400, assertTimeout(WORST_CASE_BUDGET, () -> rule.analyze(context)).stream()
                .filter(d -> d.location().startLine() > 1003).count());
    }

    /** Parses outside the timed section and checks that the input is one the API accepts. */
    private static AnalysisContext context(String source) {
        assertTrue(source.getBytes(StandardCharsets.UTF_8).length <= 128 * 1024);
        return SharedAnalysisContext.of("Sample.java", source, List.of());
    }
}
