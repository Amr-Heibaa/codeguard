package com.codeguard.core.engine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.contract.AnalysisResult;
import com.codeguard.core.contract.Limitation;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * CG-39: the expected findings of every file in samples/ (TEST_CASES.csv TC-001..042, TC-062) through the full engine with
 * {@link RuleRegistry#standard()}. Expectations are {@code RULE@line}; those of rules not registered yet are ignored until
 * they are, so registering a rule makes its fixture binding without editing this test.
 */
class SampleFixturesTest {
    private static final Path SAMPLES = Path.of("../../samples");
    private static final RuleRegistry REGISTRY = RuleRegistry.standard();

    private static final Map<String, List<String>> EXPECTED = Map.ofEntries(
            Map.entry("syntax/MissingSemicolon.java", List.of("SYN-01@3")),
            Map.entry("syntax/UnclosedString.java", List.of("SYN-02@3")),
            Map.entry("syntax/InvalidDeclaration.java", List.of("SYN-03@2")),
            Map.entry("variables/UnusedLocal.java", List.of("VAR-01@3")),
            Map.entry("variables/UndefinedVariable.java", List.of("VAR-02@3")),
            Map.entry("variables/UninitializedVariable.java", List.of("VAR-03@7")),
            Map.entry("variables/IncompatibleType.java", List.of("VAR-04@3")),
            Map.entry("variables/UnsafeConversion.java", List.of("VAR-05@3")),
            Map.entry("logic/IncorrectCondition.java", List.of("LOG-01@3", "LOG-01@6", "LOG-01@9")),
            Map.entry("logic/DeadCode.java", List.of("LOG-02@3", "LOG-02@7")),
            Map.entry("logic/EmptyBranch.java", List.of("LOG-03@3", "LOG-03@8", "LOG-03@14")),
            Map.entry("logic/InfiniteLoop.java", List.of("LOG-04@4", "LOG-04@11")),
            Map.entry("logic/MissingReturn.java", List.of("LOG-05@2")),
            Map.entry("logic/WrongLoopCondition.java", List.of("LOG-06@4", "LOG-06@7")),
            Map.entry("logic/DivisionByZero.java", List.of("LOG-07@5", "LOG-07@6", "VAR-05@8")),
            Map.entry("maintainability/DuplicateCode.java", List.of("QUAL-01@13")),
            Map.entry("maintainability/MissingDocumentation.java", List.of("QUAL-02@2", "QUAL-02@4")),
            Map.entry("maintainability/PoorNaming.java", List.of("VAR-01@5", "QUAL-03@1", "QUAL-03@2", "QUAL-03@4", "QUAL-03@5")),
            Map.entry("maintainability/DeepNesting.java", List.of("QUAL-04@7")),
            Map.entry("maintainability/LongMethod.java", List.of("QUAL-05@2")),
            Map.entry("maintainability/TooManyParameters.java", List.of("QUAL-06@2")),
            Map.entry("valid/ValidExample.java", List.of()),
            Map.entry("valid/CorrectedLogic.java", List.of()),
            Map.entry("valid/CorrectedVariables.java", List.of()));

    static Stream<String> fixtures() throws Exception {
        try (Stream<Path> files = Files.walk(SAMPLES)) {
            List<String> found = files.filter(f -> f.toString().endsWith(".java"))
                    .map(f -> SAMPLES.relativize(f).toString().replace('\\', '/')).sorted().toList();
            assertEquals(new TreeSet<>(EXPECTED.keySet()), new TreeSet<>(found), "every sample needs an expectation");
            return found.stream();
        }
    }

    @ParameterizedTest
    @MethodSource("fixtures")
    void sampleGivesExactlyTheExpectedFindings(String fixture) throws Exception {
        String source = Files.readString(SAMPLES.resolve(fixture));
        AnalysisResult result = new AnalysisEngine(REGISTRY).analyze(UUID.randomUUID(), Path.of(fixture).getFileName().toString(), source);
        Set<String> actual = result.defects().stream()
                .map(d -> d.ruleId() + "@" + (d.location() == null ? "?" : d.location().startLine())).collect(Collectors.toCollection(TreeSet::new));
        Set<String> expected = EXPECTED.get(fixture).stream()
                .filter(e -> REGISTRY.find(e.substring(0, e.indexOf('@'))).isPresent()).collect(Collectors.toCollection(TreeSet::new));
        assertEquals(expected, actual, fixture);
        assertTrue(result.limitations().stream().map(Limitation::code).noneMatch("ANALYSIS_FAILURE"::equals), fixture);
    }
}
