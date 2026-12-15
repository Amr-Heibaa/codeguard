package com.codeguard.core.engine;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleInfo;
import com.codeguard.core.contract.SourceLocation;
import java.util.List;
import java.util.function.Function;

/** A catalog rule with scripted behavior. */
record StubRule(String id, Function<AnalysisContext, List<Defect>> body) implements AnalysisRule {
    static StubRule finding(String id, SourceLocation... locations) {
        return new StubRule(id, ctx -> java.util.Arrays.stream(locations).map(l -> defect(id, l)).toList());
    }

    static RuleInfo info(String id) {
        return RuleCatalog.V1.stream().filter(r -> r.id().equals(id)).findFirst().orElseThrow();
    }

    static Defect defect(String ruleId, SourceLocation location) {
        RuleInfo r = info(ruleId);
        return new Defect("provisional", ruleId, r.category(), r.defaultSeverity(), r.defaultConfidence(), r.name(),
                "stub", "A.java", location, null);
    }

    static SourceLocation at(int line, int column) {
        return new SourceLocation(line, column, line, column + 1);
    }

    @Override
    public Category category() {
        return info(id).category();
    }

    @Override
    public List<Defect> analyze(AnalysisContext context) {
        return body.apply(context);
    }
}
