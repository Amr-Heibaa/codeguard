package com.codeguard.core.engine;

import com.codeguard.core.compiler.SyntaxRules;
import com.codeguard.core.compiler.VariableRules;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleCatalogResponse;
import com.codeguard.core.contract.RuleInfo;
import com.codeguard.core.rules.ConditionalExpressionRule;
import com.codeguard.core.rules.DeadCodeRule;
import com.codeguard.core.rules.DivisionByZeroRule;
import com.codeguard.core.rules.DuplicateCodeRule;
import com.codeguard.core.rules.EmptyBranchRule;
import com.codeguard.core.rules.InfiniteLoopRule;
import com.codeguard.core.rules.LoopConditionRule;
import com.codeguard.core.rules.MethodLengthRule;
import com.codeguard.core.rules.MissingDocumentationRule;
import com.codeguard.core.rules.MissingReturnRule;
import com.codeguard.core.rules.NamingConventionRule;
import com.codeguard.core.rules.NestingDepthRule;
import com.codeguard.core.rules.ParameterCountRule;
import com.codeguard.core.rules.UnsafeConversionRule;
import com.codeguard.core.rules.UnusedVariableRule;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

/** The implemented rules, each checked against {@link RuleCatalog#V1}. Immutable. */
public final class RuleRegistry {
    private final Map<String, AnalysisRule> rules = new HashMap<>();

    public RuleRegistry(List<AnalysisRule> implemented) {
        for (AnalysisRule rule : implemented) {
            RuleInfo info = RuleCatalog.V1.stream().filter(r -> r.id().equals(rule.id())).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Rule not in catalog v1: " + rule.id()));
            if (info.category() != rule.category()) {
                throw new IllegalArgumentException("Category differs from catalog v1: " + rule.id());
            }
            if (rules.put(rule.id(), rule) != null) {
                throw new IllegalArgumentException("Rule registered twice: " + rule.id());
            }
        }
    }

    /** Every implemented rule. Rule owners: add your rule here, nothing else in the engine changes. */
    public static RuleRegistry standard() {
        return new RuleRegistry(Stream.of(
                        SyntaxRules.all(),
                        VariableRules.all(),
                        List.<AnalysisRule>of(new UnusedVariableRule(), new UnsafeConversionRule(),
                                new DuplicateCodeRule(), new NestingDepthRule(), new MethodLengthRule(),
                                new ParameterCountRule(), new EmptyBranchRule(), new InfiniteLoopRule(),
                                new LoopConditionRule(), new ConditionalExpressionRule(), new DeadCodeRule(),
                                new MissingReturnRule(), new DivisionByZeroRule(), new MissingDocumentationRule(),
                                new NamingConventionRule()))
                .flatMap(List::stream).toList());
    }

    /** Body of GET /api/v1/rules: the full frozen catalog, including rules not implemented yet. */
    public static RuleCatalogResponse catalog() {
        return new RuleCatalogResponse(RuleCatalog.V1);
    }

    Optional<AnalysisRule> find(String ruleId) {
        return Optional.ofNullable(rules.get(ruleId));
    }
}
