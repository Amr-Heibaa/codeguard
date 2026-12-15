package com.codeguard.core.engine;

import com.codeguard.core.ast.AstParser;
import com.codeguard.core.ast.ParsedSource;
import com.codeguard.core.ast.SharedAnalysisContext;
import com.codeguard.core.compiler.CompilerAnalyzer;
import com.codeguard.core.compiler.DiagnosticOwnership;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Limitation;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleExecutionStatus;
import com.codeguard.core.contract.RuleInfo;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.RuleStatus;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Runs one analysis (D-034): javac once, one shared AST parse, then every registered rule. A failure in
 * one stage or rule is disclosed and never discards the others' findings. Exception text is never
 * returned because it may quote the submitted source.
 */
public final class AnalysisEngine {
    private final RuleRegistry rules;
    private final BiFunction<String, String, CompilerAnalyzer.Output> compiler;
    private final Function<String, ParsedSource> parser;

    public AnalysisEngine(RuleRegistry rules) {
        this(rules, CompilerAnalyzer::analyze, AstParser::parse);
    }

    /** For tests that make a stage fail. */
    AnalysisEngine(RuleRegistry rules, BiFunction<String, String, CompilerAnalyzer.Output> compiler,
            Function<String, ParsedSource> parser) {
        this.rules = rules;
        this.compiler = compiler;
        this.parser = parser;
    }

    /** The request must already have passed {@code RequestValidator}. */
    public AnalysisResult analyze(UUID analysisId, String fileName, String sourceCode) {
        Instant analyzedAt = Instant.now();
        long start = System.nanoTime();

        // StackOverflowError: deeply nested source overflows the recursive compiler, parser or rule visitors.
        CompilerAnalyzer.Output compiled = null;
        try {
            compiled = compiler.apply(fileName, sourceCode);
        } catch (Exception | StackOverflowError e) {
            // Disclosed below.
        }
        ParsedSource ast;
        try {
            ast = parser.apply(sourceCode);
        } catch (Exception | StackOverflowError e) {
            ast = ParsedSource.unavailable("The parser failed on this source; AST-based rules were skipped.");
        }

        List<Limitation> limitations = new ArrayList<>(compiled != null ? compiled.limitations() : List.of(new Limitation(
                SummaryGenerator.ANALYSIS_FAILURE, "Compiler analysis failed; compiler-based rules were skipped.")));
        limitations.addAll(ast.limitations());

        AnalysisContext context = new SharedAnalysisContext(fileName, sourceCode,
                compiled != null ? compiled.diagnostics() : List.of(), ast);
        List<Defect> findings = new ArrayList<>();
        List<RuleStatus> statuses = new ArrayList<>();
        for (RuleInfo info : RuleCatalog.V1) {
            statuses.add(run(info, compiled, context, findings));
        }
        return SummaryGenerator.generate(analysisId, fileName, analyzedAt, (System.nanoTime() - start) / 1_000_000,
                DefectAggregator.aggregate(findings), limitations, statuses);
    }

    private RuleStatus run(RuleInfo info, CompilerAnalyzer.Output compiled, AnalysisContext context, List<Defect> findings) {
        Optional<AnalysisRule> rule = rules.find(info.id());
        if (rule.isEmpty()) {
            return new RuleStatus(info.id(), RuleExecutionStatus.SKIPPED, "Rule is not implemented yet.");
        }
        Optional<String> missing = missingPrerequisite(info, compiled, context);
        if (missing.isPresent()) {
            return new RuleStatus(info.id(), RuleExecutionStatus.SKIPPED, missing.get());
        }
        try {
            List<Defect> found = List.copyOf(rule.get().analyze(context));
            if (!found.stream().allMatch(d -> d.ruleId().equals(info.id()))) {
                throw new IllegalStateException("Finding carries another rule's ID");
            }
            findings.addAll(found);
            return new RuleStatus(info.id(), RuleExecutionStatus.EXECUTED, null);
        } catch (RuleSkippedException e) {
            return new RuleStatus(info.id(), RuleExecutionStatus.SKIPPED,
                    e.getMessage() != null ? e.getMessage() : "A prerequisite of this rule is missing.");
        } catch (Exception | StackOverflowError e) {
            return new RuleStatus(info.id(), RuleExecutionStatus.FAILED, "The rule failed unexpectedly.");
        }
    }

    /** Rules owning a javac code need the compiler stage (all but SYN-* also its semantic pass, flow rules also its flow pass); the rest need the AST. */
    private static Optional<String> missingPrerequisite(RuleInfo info, CompilerAnalyzer.Output compiled, AnalysisContext context) {
        if (!DiagnosticOwnership.TABLE.containsValue(info.id())) {
            return context.ast().isComplete() ? Optional.empty() : Optional.of("The source could not be parsed.");
        }
        if (compiled == null) {
            return Optional.of("Compiler analysis failed.");
        }
        if (disclosed(compiled, CompilerAnalyzer.SEMANTIC_ANALYSIS_SKIPPED) && info.category() != Category.SYNTAX) {
            return Optional.of("Syntax errors stopped the compiler's semantic checks.");
        }
        // Flow may have run for some classes only: a rule with a diagnostic still reports it.
        if (disclosed(compiled, CompilerAnalyzer.FLOW_ANALYSIS_SKIPPED) && DiagnosticOwnership.isFlowRule(info.id())
                && compiled.diagnostics().stream().noneMatch(d -> info.id().equals(DiagnosticOwnership.TABLE.get(d.code())))) {
            return Optional.of("Other compiler errors stopped the data-flow checks.");
        }
        return Optional.empty();
    }

    private static boolean disclosed(CompilerAnalyzer.Output compiled, String code) {
        return compiled.limitations().stream().anyMatch(l -> l.code().equals(code));
    }
}
