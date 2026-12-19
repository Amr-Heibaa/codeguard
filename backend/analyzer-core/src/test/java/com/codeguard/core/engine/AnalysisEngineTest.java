package com.codeguard.core.engine;

import static com.codeguard.core.engine.StubRule.at;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.ast.AstParser;
import com.codeguard.core.compiler.CompilerAnalyzer;
import com.codeguard.core.compiler.CompilerDiagnosticRule;
import com.codeguard.core.compiler.SyntaxRules;
import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.AnalysisStatus;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleExecutionStatus;
import com.codeguard.core.contract.RuleInfo;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.RuleStatus;
import com.codeguard.core.contract.Summary;
import com.codeguard.core.rules.MethodLengthRule;
import com.codeguard.core.rules.NestingDepthRule;
import com.codeguard.core.rules.ParameterCountRule;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class AnalysisEngineTest {
    private static final String VALID = "class A {\n    int twice(int x) {\n        return x * 2;\n    }\n}\n";
    private static final String SYNTAX_ERROR = "class A {\n    void m() {\n        int x = 1\n    }\n}\n";
    private static final Set<String> COMPILER_OWNED =
            Set.of("SYN-01", "SYN-02", "SYN-03", "VAR-02", "VAR-03", "VAR-04", "LOG-01", "LOG-02", "LOG-05");

    /** Every catalog rule as an empty stub, with the given ones replacing theirs. */
    private static RuleRegistry allRules(AnalysisRule... overrides) {
        List<AnalysisRule> rules = new ArrayList<>(List.of(overrides));
        Set<String> replaced = rules.stream().map(AnalysisRule::id).collect(Collectors.toSet());
        RuleCatalog.V1.stream().map(RuleInfo::id).filter(id -> !replaced.contains(id))
                .forEach(id -> rules.add(StubRule.finding(id)));
        return new RuleRegistry(rules);
    }

    private static RuleRegistry withRealSyntaxRules(AnalysisRule extra) {
        List<AnalysisRule> rules = new ArrayList<>(SyntaxRules.all());
        rules.add(extra);
        return allRules(rules.toArray(AnalysisRule[]::new));
    }

    private static AnalysisResult run(AnalysisEngine engine, String source) {
        UUID id = UUID.randomUUID();
        AnalysisResult r = engine.analyze(id, "A.java", source);
        // Contract v1 invariants that hold for every result.
        assertEquals(id, r.analysisId());
        assertEquals("A.java", r.fileName());
        assertNotNull(r.analyzedAt());
        assertEquals(RuleCatalog.V1.stream().map(RuleInfo::id).toList(), r.ruleStatuses().stream().map(RuleStatus::ruleId).toList());
        assertEquals(AnalysisStatus.from(r.ruleStatuses()), r.status());
        assertEquals(Summary.of(r.defects()), r.summary());
        assertTrue(r.status() == AnalysisStatus.COMPLETE || !r.limitations().isEmpty(), "limitation required when not COMPLETE");
        return r;
    }

    private static AnalysisResult run(RuleRegistry rules, String source) {
        return run(new AnalysisEngine(rules), source);
    }

    private static RuleStatus status(AnalysisResult r, String ruleId) {
        return r.ruleStatuses().stream().filter(s -> s.ruleId().equals(ruleId)).findFirst().orElseThrow();
    }

    private static Set<String> withStatus(AnalysisResult r, RuleExecutionStatus status) {
        return r.ruleStatuses().stream().filter(s -> s.status() == status).map(RuleStatus::ruleId).collect(Collectors.toSet());
    }

    private static List<String> codes(AnalysisResult r) {
        return r.limitations().stream().map(Limitation::code).toList();
    }

    @Test
    void completeWithNoFindingsWhenEveryRuleRuns() {
        AnalysisResult r = run(allRules(), VALID);
        assertEquals(AnalysisStatus.COMPLETE, r.status());
        assertEquals(List.of(), r.defects());
        assertEquals(List.of(), r.limitations());
    }

    @Test
    void completeWithFindingsDeduplicatedSortedAndCounted() {
        AnalysisResult r = run(allRules(
                StubRule.finding("VAR-01", at(3, 1), at(1, 1), at(1, 1)), StubRule.finding("LOG-07", at(2, 1))), VALID);
        assertEquals(AnalysisStatus.COMPLETE, r.status());
        assertEquals(List.of("VAR-01", "LOG-07", "VAR-01"), r.defects().stream().map(Defect::ruleId).toList());
        assertEquals(3, r.summary().totalDefects());
        assertEquals(2, r.summary().low());
        assertEquals(1, r.summary().high());
    }

    @Test
    void oneCompileAndOneParsePerRequestAndAllRulesShareTheAst() {
        AtomicInteger compiles = new AtomicInteger();
        AtomicInteger parses = new AtomicInteger();
        List<Object> seen = new ArrayList<>();
        List<AnalysisRule> spies = RuleCatalog.V1.stream().<AnalysisRule>map(i -> new StubRule(i.id(), ctx -> {
            seen.add(ctx.ast());
            return List.of();
        })).toList();
        run(new AnalysisEngine(new RuleRegistry(spies), (f, s) -> {
            compiles.incrementAndGet();
            return CompilerAnalyzer.analyze(f, s);
        }, s -> {
            parses.incrementAndGet();
            return AstParser.parse(s);
        }), VALID);

        assertEquals(1, compiles.get());
        assertEquals(1, parses.get());
        assertEquals(RuleCatalog.V1.size(), seen.size());
        assertTrue(seen.stream().allMatch(a -> a == seen.get(0)));
    }

    @Test
    void failedRuleLosesOnlyItsOwnFindings() {
        AnalysisResult r = run(allRules(new StubRule("LOG-01", ctx -> {
            throw new IllegalStateException("secret source text");
        }), StubRule.finding("LOG-07", at(1, 1))), VALID);

        assertEquals(AnalysisStatus.PARTIAL, r.status());
        assertEquals(Set.of("LOG-01"), withStatus(r, RuleExecutionStatus.FAILED));
        assertEquals(1, r.defects().size());
        assertEquals(List.of("ANALYSIS_FAILURE"), codes(r));
        assertTrue(r.limitations().get(0).message().contains("LOG-01"));
        assertFalse(r.toString().contains("secret"), "exception text may quote source");
    }

    @Test
    void stackOverflowInARuleIsAFailedRuleNotACrash() {
        AnalysisResult r = run(allRules(new StubRule("LOG-01", ctx -> {
            throw new StackOverflowError();
        })), VALID);
        assertEquals(RuleExecutionStatus.FAILED, status(r, "LOG-01").status());
    }

    @Test
    void ruleReturningNullOrAnotherRulesFindingIsFailed() {
        AnalysisResult r = run(allRules(new StubRule("LOG-01", ctx -> null),
                new StubRule("LOG-03", ctx -> List.of(StubRule.defect("LOG-07", at(1, 1))))), VALID);
        assertEquals(Set.of("LOG-01", "LOG-03"), withStatus(r, RuleExecutionStatus.FAILED));
        assertEquals(List.of(), r.defects());
    }

    @Test
    void ruleSkippingItselfKeepsItsReason() {
        AnalysisResult r = run(allRules(new StubRule("VAR-05", ctx -> {
            throw new RuleSkippedException("External type unavailable");
        }), new StubRule("LOG-01", ctx -> {
            throw new RuleSkippedException(null);
        })), VALID);
        assertEquals(AnalysisStatus.PARTIAL, r.status());
        assertEquals(new RuleStatus("VAR-05", RuleExecutionStatus.SKIPPED, "External type unavailable"), status(r, "VAR-05"));
        assertEquals(RuleExecutionStatus.SKIPPED, status(r, "LOG-01").status());
        assertEquals(List.of("RULES_SKIPPED"), codes(r));
    }

    @Test
    void unregisteredRulesAreVisibleAsSkipped() {
        AnalysisResult r = run(new RuleRegistry(List.of(StubRule.finding("LOG-07", at(1, 1)))), VALID);
        assertEquals(AnalysisStatus.PARTIAL, r.status());
        assertEquals(Set.of("LOG-07"), withStatus(r, RuleExecutionStatus.EXECUTED));
        assertEquals(20, withStatus(r, RuleExecutionStatus.SKIPPED).size());
    }

    @Test
    void syntaxErrorIsCompilerOnlyPartial() {
        // LOG-07 ignores the missing AST: the engine must not let it look executed.
        AnalysisResult r = run(withRealSyntaxRules(StubRule.finding("LOG-07", at(1, 1))), SYNTAX_ERROR);

        assertEquals(AnalysisStatus.PARTIAL, r.status());
        assertEquals(Set.of("SYN-01", "SYN-02", "SYN-03"), withStatus(r, RuleExecutionStatus.EXECUTED));
        assertEquals(List.of("SYN-01"), r.defects().stream().map(Defect::ruleId).toList());
        assertEquals(List.of("SEMANTIC_ANALYSIS_SKIPPED", "AST_UNAVAILABLE", "RULES_SKIPPED"), codes(r));
    }

    /** Valid Java that JavaParser 3.28.2 cannot parse: never COMPLETE, even when every rule is registered. */
    @Test
    void validLocalEnumIsPartialWithSkippedAstRules() {
        AnalysisResult r = run(allRules(new NestingDepthRule(), new MethodLengthRule(), new ParameterCountRule()),
                "class A { void f(int a, int b, int c, int d, int e, int g) { enum E { X } } }");

        assertEquals(AnalysisStatus.PARTIAL, r.status());
        assertEquals(List.of("AST_UNAVAILABLE", "RULES_SKIPPED"), codes(r));
        assertTrue(withStatus(r, RuleExecutionStatus.SKIPPED).containsAll(Set.of("QUAL-04", "QUAL-05", "QUAL-06")));
        assertEquals(List.of(), r.defects());
    }

    private static final String MISSING_RETURN = "int r() { }";

    /** Flow-owned rules on real javac diagnostics, every other rule stubbed. */
    private static AnalysisResult runFlowRules(String source) {
        return run(allRules(new CompilerDiagnosticRule("VAR-03", "fix"), new CompilerDiagnosticRule("LOG-02", "fix"),
                new CompilerDiagnosticRule("LOG-05", "fix")), source);
    }

    @Test
    void typeErrorHidesFlowChecksSoTheirRulesAreSkipped() {
        for (String error : List.of("int t = \"s\";", "int t = missing;", "Unknown t;")) {
            AnalysisResult r = runFlowRules("class A { " + MISSING_RETURN + " " + error + " }");
            assertEquals(Set.of("VAR-03", "LOG-02", "LOG-05"), withStatus(r, RuleExecutionStatus.SKIPPED), error);
            assertEquals(AnalysisStatus.PARTIAL, r.status());
            assertTrue(codes(r).contains("FLOW_ANALYSIS_SKIPPED"), error);
        }
    }

    @Test
    void flowErrorsAloneMeanFlowChecksRan() {
        AnalysisResult r = runFlowRules("class A { " + MISSING_RETURN + " void m() { throw new Exception(); } }");
        assertEquals(List.of("LOG-05"), r.defects().stream().map(Defect::ruleId).toList());
        assertTrue(withStatus(r, RuleExecutionStatus.SKIPPED).isEmpty());
    }

    @Test
    void flowErrorInOneClassHidesTheNextButItsFindingIsKept() {
        AnalysisResult r = runFlowRules("class A { " + MISSING_RETURN + " } class B { void m() { int x; x++; } }");
        assertEquals(List.of("LOG-05"), r.defects().stream().map(Defect::ruleId).toList());
        assertEquals(Set.of("VAR-03", "LOG-02"), withStatus(r, RuleExecutionStatus.SKIPPED));
    }

    @Test
    void compilerStageFailureKeepsAstFindings() {
        AnalysisResult r = run(new AnalysisEngine(allRules(StubRule.finding("LOG-07", at(1, 1))), (f, s) -> {
            throw new IllegalStateException("secret source text");
        }, AstParser::parse), VALID);

        assertEquals(AnalysisStatus.PARTIAL, r.status());
        assertEquals(COMPILER_OWNED, withStatus(r, RuleExecutionStatus.SKIPPED));
        assertEquals(1, r.defects().size());
        assertTrue(codes(r).contains("ANALYSIS_FAILURE"));
        assertFalse(r.toString().contains("secret"));
    }

    @Test
    void astStageFailureKeepsCompilerFindings() {
        AnalysisResult r = run(new AnalysisEngine(allRules(StubRule.finding("VAR-04", at(1, 1))), CompilerAnalyzer::analyze, s -> {
            throw new StackOverflowError();
        }), VALID);

        assertEquals(AnalysisStatus.PARTIAL, r.status());
        assertEquals(COMPILER_OWNED, withStatus(r, RuleExecutionStatus.EXECUTED));
        assertEquals(1, r.defects().size());
        assertTrue(codes(r).contains("AST_UNAVAILABLE"));
    }

    @Test
    void bothStagesFailingIsFailedWithNoFindings() {
        AnalysisResult r = run(new AnalysisEngine(allRules(StubRule.finding("LOG-07", at(1, 1))), (f, s) -> {
            throw new IllegalStateException();
        }, s -> {
            throw new IllegalStateException();
        }), VALID);
        assertEquals(AnalysisStatus.FAILED, r.status());
        assertEquals(List.of(), r.defects());
    }

    @Test
    void standardEngineIsDeterministicOnRealSource() {
        String source = "import java.util.*;\nclass A {\n    int m() {\n        int unused = 1;\n        int bad = \"x\";\n        return missing;\n    }\n}\n";
        AnalysisEngine engine = new AnalysisEngine(RuleRegistry.standard());
        AnalysisResult first = run(engine, source);
        AnalysisResult second = run(engine, source);

        assertTrue(first.defects().stream().map(Defect::ruleId).toList().containsAll(List.of("VAR-01", "VAR-02", "VAR-04")));
        assertEquals(first.defects(), second.defects());
        assertEquals(first.limitations(), second.limitations());
        assertEquals(first.ruleStatuses(), second.ruleStatuses());
    }

    @Test
    void deeplyNestedSourceStillReturnsAResult() {
        String source = "class A { int x = " + "(".repeat(20_000) + "1" + ")".repeat(20_000) + "; }";
        run(new AnalysisEngine(RuleRegistry.standard()), source);
    }
}
