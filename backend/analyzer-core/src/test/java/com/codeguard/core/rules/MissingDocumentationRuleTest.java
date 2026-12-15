package com.codeguard.core.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.codeguard.core.ast.SharedAnalysisContext;
import com.codeguard.core.contract.Category;
import com.codeguard.core.contract.Confidence;
import com.codeguard.core.contract.Defect;
import com.codeguard.core.contract.RuleCatalog;
import com.codeguard.core.contract.RuleSkippedException;
import com.codeguard.core.contract.Severity;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class MissingDocumentationRuleTest {
    private final MissingDocumentationRule rule = new MissingDocumentationRule();

    private List<Defect> analyze(String source) {
        return rule.analyze(SharedAnalysisContext.of("Sample.java", source, List.of()));
    }

    @Test
    void identityMatchesFrozenCatalog() {
        assertEquals("QUAL-02", rule.id());
        assertEquals(Category.QUALITY, rule.category());
        assertTrue(RuleCatalog.V1.stream().anyMatch(info -> info.id().equals(rule.id())));
    }

    @Test
    void reportsOnlyUndocumentedPublicClassesAndMethods() {
        String source = """
                public class PublicApi {
                    public void run() {}
                    private void helper() {}
                }
                class PackageApi { public void visibleMethod() {} }
                """;
        List<Defect> defects = analyze(source);
        assertEquals(List.of(1, 2, 5), defects.stream().map(d -> d.location().startLine()).toList());
        assertEquals(14, defects.get(0).location().startColumn());
        assertEquals(23, defects.get(0).location().endColumn());
        assertEquals(17, defects.get(1).location().startColumn());
        assertEquals(20, defects.get(1).location().endColumn());
        defects.forEach(defect -> {
            assertEquals(Severity.LOW, defect.severity());
            assertEquals(Confidence.DEFINITE, defect.confidence());
            assertNotNull(defect.location());
            assertNotNull(defect.suggestedFix());
        });
    }

    @Test
    void attachedJavadocQualifiesWithoutQualityAssessment() {
        String source = """
                /** */
                public class Documented {
                    /** anything */
                    public void run() {}
                }
                """;
        assertEquals(List.of(), analyze(source));
    }

    @Test
    void ordinaryCommentsDoNotQualify() {
        String source = """
                // ordinary class comment
                public class Commented {
                    /* ordinary method comment */
                    public void run() {}
                }
                """;
        assertEquals(2, analyze(source).size());
    }

    @Test
    void privateDeclarationsAndPublicNonClassTypesFollowDocumentedBoundary() {
        String source = """
                class Container { private class Hidden { private void helper() {} } }
                public interface PublicContract { void run(); }
                public record PublicRecord(int value) {}
                public enum PublicEnum { VALUE }
                """;
        List<Defect> defects = analyze(source);
        assertEquals(1, defects.size());
        assertEquals("Missing Javadoc for public method 'run'", defects.get(0).title());
    }

    @Test
    void sampleIsSyntheticAndDetected() throws Exception {
        String source = Files.readString(Path.of("../../samples/maintainability/MissingDocumentation.java"), StandardCharsets.UTF_8);
        assertEquals(2, analyze(source).size());
    }

    @Test
    void malformedInputSkipsWithoutUsingRecoveredAst() {
        RuleSkippedException error = assertThrows(RuleSkippedException.class,
                () -> analyze("public class Broken { public void run( {"));
        assertTrue(error.getMessage().contains("parsed"));
    }

    @Test
    void resultIsDeterministic() {
        String source = "public class PublicApi { public void run() {} }";
        assertEquals(analyze(source), analyze(source));
    }
}
