package com.codeguard.core.contract;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Counts that reconcile with the defect list; byCategory always holds all four categories. */
public record Summary(int totalDefects, int critical, int high, int medium, int low, Map<Category, Integer> byCategory) {
    public Summary {
        // EnumMap keeps serialization order deterministic.
        byCategory = Collections.unmodifiableMap(new EnumMap<>(byCategory));
    }

    public static Summary of(List<Defect> defects) {
        Map<Category, Integer> byCategory = new EnumMap<>(Category.class);
        for (Category c : Category.values()) byCategory.put(c, 0);
        int[] bySeverity = new int[Severity.values().length];
        for (Defect d : defects) {
            bySeverity[d.severity().ordinal()]++;
            byCategory.merge(d.category(), 1, Integer::sum);
        }
        return new Summary(defects.size(), bySeverity[0], bySeverity[1], bySeverity[2], bySeverity[3], byCategory);
    }
}
