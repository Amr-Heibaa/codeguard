package com.codeguard.core.engine;

import static com.codeguard.core.engine.StubRule.at;
import static com.codeguard.core.engine.StubRule.defect;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.Severity;
import com.codeguard.core.contract.SourceLocation;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

class DefectAggregatorTest {
    @Test
    void sortsByPositionThenRuleWithUnknownLocationsLastAndRenumbers() {
        List<Defect> out = DefectAggregator.aggregate(List.of(
                defect("LOG-07", null), defect("VAR-01", at(10, 1)), defect("VAR-01", at(2, 9)),
                defect("SYN-01", at(2, 9)), defect("QUAL-06", at(2, 3))));

        assertEquals(List.of("QUAL-06", "SYN-01", "VAR-01", "VAR-01", "LOG-07"), out.stream().map(Defect::ruleId).toList());
        assertEquals(List.of("defect-1", "defect-2", "defect-3", "defect-4", "defect-5"), out.stream().map(Defect::id).toList());
        assertNull(out.get(4).location(), "unknown location must stay null");
    }

    @Test
    void sameRuleAndLocationIsOneDefectButOtherRulesAndRangesAreKept() {
        SourceLocation wider = new SourceLocation(1, 1, 1, 9);
        List<Defect> out = DefectAggregator.aggregate(List.of(
                defect("VAR-01", at(1, 1)), defect("VAR-01", at(1, 1)), defect("VAR-01", wider), defect("VAR-05", at(1, 1)),
                defect("LOG-07", null), defect("LOG-07", null)));

        assertEquals(4, out.size());
    }

    @Test
    void resultDoesNotDependOnInputOrder() {
        List<Defect> input = new ArrayList<>();
        for (Severity s : Severity.values()) {
            for (String text : List.of("b", "a")) {
                Defect d = defect("VAR-05", at(1, 1));
                input.add(new Defect("x", d.ruleId(), d.category(), s, d.confidence(), d.title(), text, d.fileName(), d.location(), null));
            }
        }
        input.add(defect("VAR-05", new SourceLocation(1, 1, 3, 1)));
        input.add(defect("VAR-05", null));
        List<Defect> expected = DefectAggregator.aggregate(input);

        assertEquals(Severity.CRITICAL, expected.get(0).severity(), "the most severe duplicate survives");
        assertEquals("a", expected.get(0).description());
        for (int seed = 0; seed < 20; seed++) {
            Collections.shuffle(input, new Random(seed));
            assertEquals(expected, DefectAggregator.aggregate(input));
        }
    }
}
