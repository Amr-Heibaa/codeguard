package com.codeguard.core.contract;

import java.util.List;

/** Body of GET /api/v1/rules. */
public record RuleCatalogResponse(List<RuleInfo> rules) {
    public RuleCatalogResponse {
        rules = List.copyOf(rules);
    }
}
