package com.codeguard.core.engine;

import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.SourceLocation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Contract v1 ordering and dedup: sorted by start position (unknown locations last), then rule ID; one
 * defect per {@code ruleId + location}; IDs renumbered {@code defect-<n>}. The remaining sort keys only
 * break ties, so the result never depends on the order rules reported in.
 */
final class DefectAggregator {
    private static final Comparator<Defect> ORDER = Comparator
            .comparing(Defect::location, Comparator.nullsLast(
                    Comparator.comparingInt(SourceLocation::startLine).thenComparingInt(SourceLocation::startColumn)))
            .thenComparing(Defect::ruleId)
            .thenComparing(Defect::location, Comparator.nullsLast(
                    Comparator.comparingInt(SourceLocation::endLine).thenComparingInt(SourceLocation::endColumn)))
            .thenComparing(Defect::severity)
            .thenComparing(Defect::confidence)
            .thenComparing(Defect::title)
            .thenComparing(Defect::description)
            .thenComparing(Defect::suggestedFix, Comparator.nullsLast(Comparator.naturalOrder()));

    private record Key(String ruleId, SourceLocation location) {}

    private DefectAggregator() {}

    static List<Defect> aggregate(Collection<Defect> findings) {
        Set<Key> seen = new HashSet<>();
        List<Defect> out = new ArrayList<>();
        for (Defect d : findings.stream().sorted(ORDER).toList()) {
            if (seen.add(new Key(d.ruleId(), d.location()))) {
                out.add(new Defect("defect-" + (out.size() + 1), d.ruleId(), d.category(), d.severity(), d.confidence(),
                        d.title(), d.description(), d.fileName(), d.location(), d.suggestedFix()));
            }
        }
        return List.copyOf(out);
    }
}
