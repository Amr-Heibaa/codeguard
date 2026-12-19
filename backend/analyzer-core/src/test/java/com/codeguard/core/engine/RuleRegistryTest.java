package com.codeguard.core.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.compiler.DiagnosticOwnership;
import com.codeguard.core.contract.AnalysisContext;
import com.codeguard.core.contract.AnalysisRule;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleInfo;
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
    void standardRegistryHoldsAllTwentyOneCatalogRules() {
        assertEquals(21, RuleCatalog.V1.size());
        for (RuleInfo info : RuleCatalog.V1) {
            assertTrue(RuleRegistry.standard().find(info.id()).isPresent(), info.id());
        }
    }

    @Test
    void everyJavacCodeIsOwnedByARegisteredRule() {
        DiagnosticOwnership.TABLE.forEach((code, owner) ->
                assertTrue(RuleRegistry.standard().find(owner).isPresent(), code + " -> " + owner));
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
