
package com.qualitrack.analysis.recommendations;

import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisMetric;
import com.qualitrack.entity.MetricType;
import com.qualitrack.entity.Recommendation;
import com.qualitrack.entity.RecommendationSeverity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationEngineTests {

    private RecommendationEngine engine;
    private Analysis analysis;

    @BeforeEach
    void setUp() {
        engine = new RecommendationEngine();
        analysis = new Analysis();
    }

    private AnalysisMetric metric(
            String key, String value, MetricType type) {

        AnalysisMetric metric = new AnalysisMetric();
        metric.setAnalysis(analysis);
        metric.setMetricKey(key);
        metric.setMetricValue(value);
        metric.setMetricType(type);
        return metric;
    }

    private List<Recommendation> generate(AnalysisMetric... metrics) {
        return engine.generateRecommendations(
                analysis, List.of(metrics));
    }

    private Recommendation find(
            List<Recommendation> recommendations, String title) {

        return recommendations.stream()
                .filter(r -> r.getTitle().equals(title))
                .findFirst()
                .orElseThrow();
    }


    @Test
    void shouldReturnEmptyWhenNoMetricsExist() {
        assertTrue(engine.generateRecommendations(
                analysis, List.of()).isEmpty());
    }

    @Test
    void shouldGenerateAllNineRecommendations() {
        List<Recommendation> results = generate(
                metric("BUGS", "10", MetricType.NUMERIC),
                metric("VULNERABILITIES", "2", MetricType.NUMERIC),
                metric("CODE_SMELLS", "50", MetricType.NUMERIC),
                metric("SECURITY_RATING", "4", MetricType.RATING),
                metric("RELIABILITY_RATING", "5", MetricType.RATING),
                metric("SQALE_RATING", "4", MetricType.RATING),
                metric("COVERAGE", "40", MetricType.NUMERIC),
                metric("DUPLICATED_LINES_DENSITY", "10", MetricType.NUMERIC),
                metric("QUALITY_GATE", "ERROR", MetricType.TEXT)
        );

        assertEquals(9, results.size());
    }

    @Test
    void shouldAssignHighSeverityForOneToNineBugs() {
        List<Recommendation> results = generate(
                metric("BUGS", "9", MetricType.NUMERIC));

        assertEquals(RecommendationSeverity.HIGH,
                find(results, "Bugs detected in the project").getSeverity());
    }

    @Test
    void shouldAssignCriticalSeverityForTenOrMoreBugs() {
        List<Recommendation> results = generate(
                metric("BUGS", "10", MetricType.NUMERIC));

        assertEquals(RecommendationSeverity.CRITICAL,
                find(results, "Bugs detected in the project").getSeverity());
    }

    @Test
    void shouldIgnoreZeroAndNegativeBugs() {
        assertTrue(generate(
                metric("BUGS", "0", MetricType.NUMERIC)).isEmpty());

        assertTrue(generate(
                metric("BUGS", "-1", MetricType.NUMERIC)).isEmpty());
    }

    @Test
    void shouldGenerateCriticalVulnerabilityRecommendation() {
        List<Recommendation> results = generate(
                metric("VULNERABILITIES", "1", MetricType.NUMERIC));

        assertEquals(RecommendationSeverity.CRITICAL,
                find(results, "Security vulnerabilities detected")
                        .getSeverity());
    }

    @Test
    void shouldIgnoreZeroVulnerabilities() {
        assertTrue(generate(
                metric("VULNERABILITIES", "0", MetricType.NUMERIC))
                .isEmpty());
    }

    @Test
    void shouldAssignMediumSeverityForCodeSmellsBelowFifty() {
        List<Recommendation> results = generate(
                metric("CODE_SMELLS", "49", MetricType.NUMERIC));

        assertEquals(RecommendationSeverity.MEDIUM,
                find(results, "Code smells detected").getSeverity());
    }

    @Test
    void shouldAssignHighSeverityForFiftyOrMoreCodeSmells() {
        List<Recommendation> results = generate(
                metric("CODE_SMELLS", "50", MetricType.NUMERIC));

        assertEquals(RecommendationSeverity.HIGH,
                find(results, "Code smells detected").getSeverity());
    }

    @Test
    void shouldIgnoreZeroCodeSmells() {
        assertTrue(generate(
                metric("CODE_SMELLS", "0", MetricType.NUMERIC)).isEmpty());
    }

    @Test
    void shouldGenerateHighSecurityRatingAtGradeC() {
        List<Recommendation> results = generate(
                metric("SECURITY_RATING", "3", MetricType.RATING));

        Recommendation recommendation =
                find(results, "Poor security rating");

        assertEquals(RecommendationSeverity.HIGH,
                recommendation.getSeverity());
        assertTrue(recommendation.getDescription().contains("C"));
    }

    @Test
    void shouldGenerateCriticalSecurityRatingAtGradeDOrE() {
        List<Recommendation> results = generate(
                metric("SECURITY_RATING", "4", MetricType.RATING));

        assertEquals(RecommendationSeverity.CRITICAL,
                find(results, "Poor security rating").getSeverity());
    }

    @Test
    void shouldIgnoreGoodSecurityRating() {
        assertTrue(generate(
                metric("SECURITY_RATING", "2", MetricType.RATING))
                .isEmpty());
    }

    @Test
    void shouldGenerateHighReliabilityRatingAtGradeC() {
        List<Recommendation> results = generate(
                metric("RELIABILITY_RATING", "3", MetricType.RATING));

        assertEquals(RecommendationSeverity.HIGH,
                find(results, "Poor reliability rating").getSeverity());
    }

    @Test
    void shouldGenerateCriticalReliabilityRatingAtGradeDOrE() {
        List<Recommendation> results = generate(
                metric("RELIABILITY_RATING", "4", MetricType.RATING));

        assertEquals(RecommendationSeverity.CRITICAL,
                find(results, "Poor reliability rating").getSeverity());
    }

    @Test
    void shouldIgnoreGoodReliabilityRating() {
        assertTrue(generate(
                metric("RELIABILITY_RATING", "2", MetricType.RATING))
                .isEmpty());
    }

    @Test
    void shouldGenerateMediumMaintainabilityRatingAtGradeC() {
        List<Recommendation> results = generate(
                metric("SQALE_RATING", "3", MetricType.RATING));

        assertEquals(RecommendationSeverity.MEDIUM,
                find(results, "Poor maintainability rating").getSeverity());
    }

    @Test
    void shouldGenerateHighMaintainabilityRatingAtGradeDOrE() {
        List<Recommendation> results = generate(
                metric("SQALE_RATING", "4", MetricType.RATING));

        assertEquals(RecommendationSeverity.HIGH,
                find(results, "Poor maintainability rating").getSeverity());
    }

    @Test
    void shouldIgnoreGoodMaintainabilityRating() {
        assertTrue(generate(
                metric("SQALE_RATING", "2", MetricType.RATING))
                .isEmpty());
    }

    @Test
    void shouldAssignHighSeverityBelowFiftyPercentCoverage() {
        List<Recommendation> results = generate(
                metric("COVERAGE", "49.9", MetricType.NUMERIC));

        assertEquals(RecommendationSeverity.HIGH,
                find(results, "Low test coverage").getSeverity());
    }

    @Test
    void shouldAssignMediumSeverityAtFiftyPercentCoverage() {
        List<Recommendation> results = generate(
                metric("COVERAGE", "50", MetricType.NUMERIC));

        assertEquals(RecommendationSeverity.MEDIUM,
                find(results, "Low test coverage").getSeverity());
    }

    @Test
    void shouldIgnoreCoverageAtOrAboveEightyPercent() {
        assertTrue(generate(
                metric("COVERAGE", "80", MetricType.NUMERIC)).isEmpty());

        assertTrue(generate(
                metric("COVERAGE", "100", MetricType.NUMERIC)).isEmpty());
    }

    @Test
    void shouldAssignMediumSeverityForDuplicationAboveFive() {
        List<Recommendation> results = generate(
                metric("DUPLICATED_LINES_DENSITY", "6",
                        MetricType.NUMERIC));

        assertEquals(RecommendationSeverity.MEDIUM,
                find(results, "High code duplication").getSeverity());
    }

    @Test
    void shouldAssignHighSeverityForDuplicationAtTenOrAbove() {
        List<Recommendation> results = generate(
                metric("DUPLICATED_LINES_DENSITY", "10",
                        MetricType.NUMERIC));

        assertEquals(RecommendationSeverity.HIGH,
                find(results, "High code duplication").getSeverity());
    }

    @Test
    void shouldIgnoreDuplicationAtOrBelowFive() {
        assertTrue(generate(
                metric("DUPLICATED_LINES_DENSITY", "5",
                        MetricType.NUMERIC)).isEmpty());
    }

    @Test
    void shouldIgnorePassingQualityGate() {
        assertTrue(generate(
                metric("QUALITY_GATE", "OK", MetricType.TEXT))
                .isEmpty());

        assertTrue(generate(
                metric("QUALITY_GATE", "PASSED", MetricType.TEXT))
                .isEmpty());
    }

    @Test
    void shouldIgnoreQualityGateWhenMetricIsNumeric() {
        assertTrue(generate(
                metric("QUALITY_GATE", "ERROR", MetricType.NUMERIC))
                .isEmpty());
    }

    @Test
    void shouldGenerateCriticalRecommendationForFailedQualityGate() {
        List<Recommendation> results = generate(
                metric("QUALITY_GATE", "ERROR", MetricType.TEXT));

        assertEquals(RecommendationSeverity.CRITICAL,
                find(results, "Quality gate failed").getSeverity());
    }

    @Test
    void shouldHandleQualityGateCaseInsensitively() {
        assertTrue(generate(
                metric("QUALITY_GATE", "ok", MetricType.TEXT))
                .isEmpty());

        assertTrue(generate(
                metric("QUALITY_GATE", "passed", MetricType.TEXT))
                .isEmpty());
    }

    @Test
    void shouldHandleMetricKeysCaseInsensitively() {
        List<Recommendation> results = generate(
                metric("bugs", "1", MetricType.NUMERIC));

        assertEquals(1, results.size());
        assertEquals("Bugs detected in the project",
                results.get(0).getTitle());
    }

    @Test
    void shouldIgnoreMissingMetricValues() {
        assertTrue(engine.generateRecommendations(
                analysis, new ArrayList<>()).isEmpty());
    }

    @Test
    void shouldIgnoreInvalidNumericMetricValues() {
        List<Recommendation> results = generate(
                metric("BUGS", "invalid", MetricType.NUMERIC),
                metric("COVERAGE", "unknown", MetricType.NUMERIC));

        assertTrue(results.isEmpty());
    }

    @Test
    void shouldIgnoreTextMetricsForNumericRules() {
        List<Recommendation> results = generate(
                metric("BUGS", "10", MetricType.TEXT),
                metric("COVERAGE", "20", MetricType.TEXT));

        assertTrue(results.isEmpty());
    }

    @Test
    void shouldIgnoreUnknownRatingGradeWithoutCrashing() {
        List<Recommendation> results = generate(
                metric("SECURITY_RATING", "3.5", MetricType.RATING));

        Recommendation recommendation =
                find(results, "Poor security rating");

        assertTrue(recommendation.getDescription().contains("Unknown"));
        assertEquals(RecommendationSeverity.HIGH,
                recommendation.getSeverity());
    }

    @Test
    void shouldKeepFirstMetricWhenDuplicateKeysExist() {
        List<AnalysisMetric> metrics = List.of(
                metric("BUGS", "0", MetricType.NUMERIC),
                metric("BUGS", "10", MetricType.NUMERIC)
        );

        assertTrue(engine.generateRecommendations(
                analysis, metrics).isEmpty());
    }

    @Test
    void shouldAttachAnalysisAndPopulateRecommendationFields() {
        List<Recommendation> results = generate(
                metric("BUGS", "2", MetricType.NUMERIC));

        Recommendation recommendation = results.get(0);

        assertSame(analysis, recommendation.getAnalysis());
        assertNotNull(recommendation.getTitle());
        assertNotNull(recommendation.getDescription());
        assertNotNull(recommendation.getSuggestedAction());
        assertEquals(RecommendationSeverity.HIGH,
                recommendation.getSeverity());
    }

    @Test
    void shouldTrimNumericMetricValues() {
        List<Recommendation> results = generate(
                metric("BUGS", " 2 ", MetricType.NUMERIC));

        assertEquals(1, results.size());
    }

    @Test
    void shouldTrimQualityGateValue() {
        List<Recommendation> results = generate(
                metric("QUALITY_GATE", " ERROR ", MetricType.TEXT));

        assertTrue(find(results, "Quality gate failed")
                .getDescription().contains("ERROR"));
    }


@Test
void shouldHandleUnknownReliabilityRatingGrade() {

    List<Recommendation> results = generate(
            metric("RELIABILITY_RATING", "3.5", MetricType.RATING));

    Recommendation recommendation =
            find(results, "Poor reliability rating");

    assertTrue(recommendation.getDescription().contains("Unknown"));
    assertEquals(RecommendationSeverity.HIGH,
            recommendation.getSeverity());
}

@Test
void shouldHandleUnknownMaintainabilityRatingGrade() {

    List<Recommendation> results = generate(
            metric("SQALE_RATING", "3.5", MetricType.RATING));

    Recommendation recommendation =
            find(results, "Poor maintainability rating");

    assertTrue(recommendation.getDescription().contains("Unknown"));
    assertEquals(RecommendationSeverity.MEDIUM,
            recommendation.getSeverity());
}

}
