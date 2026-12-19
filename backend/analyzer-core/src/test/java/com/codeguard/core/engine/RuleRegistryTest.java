package com.codeguard.core.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleCatalog;
import java.util.List;
import org.junit.jupiter.api.Test;

class RuleRegistryTest {
    @Test
    void findsRegisteredRulesOnly() {
        RuleRegistry registry = new RuleRegistry(List.of(StubRule.finding("LOG-07")));
        assertEquals("LOG-07", registry.find("LOG-07").orElseThrow().id());
        assertTrue(registry.find("LOG-01").isEmpty());
    }

    @Test
    void rejectsDuplicateUnknownAndMiscategorizedRules() {
        assertThrows(IllegalArgumentException.class,
                () -> new RuleRegistry(List.of(StubRule.finding("LOG-07"), StubRule.finding("LOG-07"))));
        assertThrows(IllegalArgumentException.class, () -> new RuleRegistry(List.of(rule("XXX-01", Category.LOGIC))));
        assertThrows(IllegalArgumentException.class, () -> new RuleRegistry(List.of(rule("LOG-07", Category.SYNTAX))));
    }

    @Test
    void standardRegistryHoldsEveryMergedRule() {
        for (String id : List.of("SYN-01", "SYN-02", "SYN-03", "VAR-01", "VAR-02", "VAR-03", "VAR-04", "VAR-05", "LOG-01", "LOG-02", "LOG-03",
                "LOG-04", "LOG-05", "LOG-06", "LOG-07",
                "QUAL-01", "QUAL-04", "QUAL-05", "QUAL-06")) {
            assertTrue(RuleRegistry.standard().find(id).isPresent(), id);
        }
    }

    @Test
    void catalogListsAllRulesEvenWhenNotImplemented() {
        assertEquals(RuleCatalog.V1, RuleRegistry.catalog().rules());
    }

    private static AnalysisRule rule(String id, Category category) {
        return new AnalysisRule() {
            @Override public String id() { return id; }
            @Override public Category category() { return category; }
            @Override public List<Defect> analyze(AnalysisContext context) { return List.of(); }
        };
    }
}
