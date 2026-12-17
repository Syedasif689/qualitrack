
package com.qualitrack.analysis.recommendations;

import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisMetric;
import com.qualitrack.entity.MetricType;
import com.qualitrack.entity.Recommendation;
import com.qualitrack.entity.RecommendationSeverity;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.ArrayList;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class RecommendationEngine {

    public List<Recommendation> generateRecommendations(
            Analysis analysis,
            List<AnalysisMetric> metrics) {

        Map<String, AnalysisMetric> metricMap = metrics.stream()
                .collect(Collectors.toMap(
                        metric -> metric.getMetricKey().toUpperCase(),
                        Function.identity(),
                        (first, second) -> first
                ));

        List<Recommendation> recommendations = new ArrayList<>();

        checkBugs(analysis, metricMap, recommendations);
       checkVulnerabilities(analysis, metricMap, recommendations);
checkCodeSmells(analysis, metricMap, recommendations);
checkSecurityRating(analysis, metricMap, recommendations);
checkReliabilityRating(analysis, metricMap, recommendations);
checkMaintainabilityRating(analysis, metricMap, recommendations);
checkCoverage(analysis, metricMap, recommendations);
checkDuplications(analysis, metricMap, recommendations);
checkQualityGate(analysis, metricMap, recommendations);

        return recommendations;
    }

    private void checkBugs(
            Analysis analysis,
            Map<String, AnalysisMetric> metrics,
            List<Recommendation> recommendations) {

        BigDecimal bugs = getNumericValue(metrics, "BUGS");

        if (bugs == null || bugs.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        RecommendationSeverity severity =
                bugs.compareTo(BigDecimal.TEN) >= 0
                        ? RecommendationSeverity.CRITICAL
                        : RecommendationSeverity.HIGH;

        addRecommendation(
                analysis, recommendations,
                "Bugs detected in the project",
                "The project contains " + bugs
                        + " reported bugs that may affect software reliability.",
                "Review the reported bugs, identify their root causes, "
                        + "and fix them before the next release.",
                severity
        );
    }

    private void checkVulnerabilities(
            Analysis analysis,
            Map<String, AnalysisMetric> metrics,
            List<Recommendation> recommendations) {

        BigDecimal vulnerabilities =
                getNumericValue(metrics, "VULNERABILITIES");

        if (vulnerabilities == null
                || vulnerabilities.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        addRecommendation(
                analysis, recommendations,
                "Security vulnerabilities detected",
                "SonarQube reported " + vulnerabilities
                        + " security vulnerabilities in the project.",
                "Investigate the reported vulnerabilities, assess their "
                        + "impact, and remediate them as a priority.",
                RecommendationSeverity.CRITICAL
        );
    }

    private void checkCodeSmells(
            Analysis analysis,
            Map<String, AnalysisMetric> metrics,
            List<Recommendation> recommendations) {

        BigDecimal codeSmells = getNumericValue(metrics, "CODE_SMELLS");

        if (codeSmells == null
                || codeSmells.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        RecommendationSeverity severity =
                codeSmells.compareTo(BigDecimal.valueOf(50)) >= 0
                        ? RecommendationSeverity.HIGH
                        : RecommendationSeverity.MEDIUM;

        addRecommendation(
                analysis, recommendations,
                "Code smells detected",
                "The project contains " + codeSmells
                        + " code smells indicating possible maintainability issues.",
                "Refactor the affected code, remove duplication, "
                        + "and improve readability.",
                severity
        );
    }

    private void checkSecurityRating(
            Analysis analysis,
            Map<String, AnalysisMetric> metrics,
            List<Recommendation> recommendations) {

        BigDecimal rating = getNumericValue(metrics, "SECURITY_RATING");

        if (rating == null || rating.compareTo(BigDecimal.valueOf(3)) < 0) {
            return;
        }

        String grade = getRatingGrade(rating);

        addRecommendation(
                analysis, recommendations,
                "Poor security rating",
                "The project has a SonarQube security rating of "
                        + grade + " (" + rating + ").",
                "Review security hotspots and vulnerabilities, "
                        + "then improve the project's security posture.",
                rating.compareTo(BigDecimal.valueOf(4)) >= 0
                        ? RecommendationSeverity.CRITICAL
                        : RecommendationSeverity.HIGH
        );
    }

private void checkReliabilityRating(
        Analysis analysis,
        Map<String, AnalysisMetric> metrics,
        List<Recommendation> recommendations) {

    BigDecimal rating = getNumericValue(metrics, "RELIABILITY_RATING");

    if (rating == null || rating.compareTo(BigDecimal.valueOf(3)) < 0) {
        return;
    }

    String grade = getRatingGrade(rating);

    addRecommendation(
            analysis, recommendations,
            "Poor reliability rating",
            "The project has a SonarQube reliability rating of "
                    + grade + " (" + rating + "). This indicates "
                    + "reliability issues that should be investigated.",
            "Review the reported reliability issues, identify their "
                    + "root causes, and fix the affected code.",
            rating.compareTo(BigDecimal.valueOf(4)) >= 0
                    ? RecommendationSeverity.CRITICAL
                    : RecommendationSeverity.HIGH
    );
}
  
private void checkMaintainabilityRating(
        Analysis analysis,
        Map<String, AnalysisMetric> metrics,
        List<Recommendation> recommendations) {

    BigDecimal rating = getNumericValue(metrics, "SQALE_RATING");

    if (rating == null || rating.compareTo(BigDecimal.valueOf(3)) < 0) {
        return;
    }

    String grade = getRatingGrade(rating);

    addRecommendation(
            analysis, recommendations,
            "Poor maintainability rating",
            "The project has a SonarQube maintainability rating of "
                    + grade + " (" + rating + "). This indicates "
                    + "technical debt that may make future changes difficult.",
            "Review maintainability issues, prioritize technical debt, "
                    + "and refactor the affected code.",
            rating.compareTo(BigDecimal.valueOf(4)) >= 0
                    ? RecommendationSeverity.HIGH
                    : RecommendationSeverity.MEDIUM
    );
}



    private void checkCoverage(
            Analysis analysis,
            Map<String, AnalysisMetric> metrics,
            List<Recommendation> recommendations) {

        BigDecimal coverage = getNumericValue(metrics, "COVERAGE");

        if (coverage == null
                || coverage.compareTo(BigDecimal.valueOf(80)) >= 0) {
            return;
        }

        RecommendationSeverity severity =
                coverage.compareTo(BigDecimal.valueOf(50)) < 0
                        ? RecommendationSeverity.HIGH
                        : RecommendationSeverity.MEDIUM;

        addRecommendation(
                analysis, recommendations,
                "Low test coverage",
                "The project has only " + coverage
                        + "% test coverage.",
                "Write additional unit tests and integration tests "
                        + "to improve code coverage.",
                severity
        );
    }

    private void checkDuplications(
            Analysis analysis,
            Map<String, AnalysisMetric> metrics,
            List<Recommendation> recommendations) {

        BigDecimal duplication =
                getNumericValue(metrics, "DUPLICATED_LINES_DENSITY");

        if (duplication == null
                || duplication.compareTo(BigDecimal.valueOf(5)) <= 0) {
            return;
        }

        addRecommendation(
                analysis, recommendations,
                "High code duplication",
                "The project has " + duplication
                        + "% duplicated lines.",
                "Identify repeated code blocks and extract reusable "
                        + "methods or components.",
                duplication.compareTo(BigDecimal.valueOf(10)) >= 0
                        ? RecommendationSeverity.HIGH
                        : RecommendationSeverity.MEDIUM
        );
    }

    private void checkQualityGate(
            Analysis analysis,
            Map<String, AnalysisMetric> metrics,
            List<Recommendation> recommendations) {

        AnalysisMetric qualityGate = metrics.get("QUALITY_GATE");

        if (qualityGate == null
                || qualityGate.getMetricType() == MetricType.NUMERIC) {
            return;
        }

        String value = qualityGate.getMetricValue().trim();

        if ("OK".equalsIgnoreCase(value)
                || "PASSED".equalsIgnoreCase(value)) {
            return;
        }

        addRecommendation(
                analysis, recommendations,
                "Quality gate failed",
                "The project's quality gate status is " + value + ".",
                "Review the quality gate conditions and resolve "
                        + "the issues preventing the project from passing.",
                RecommendationSeverity.CRITICAL
        );
    }

    private String getRatingGrade(BigDecimal rating) {

        if (rating.compareTo(BigDecimal.ONE) == 0) return "A";
        if (rating.compareTo(BigDecimal.valueOf(2)) == 0) return "B";
        if (rating.compareTo(BigDecimal.valueOf(3)) == 0) return "C";
        if (rating.compareTo(BigDecimal.valueOf(4)) == 0) return "D";
        if (rating.compareTo(BigDecimal.valueOf(5)) == 0) return "E";

        return "Unknown";
    }

    private BigDecimal getNumericValue(
            Map<String, AnalysisMetric> metrics,
            String key) {

        AnalysisMetric metric = metrics.get(key);

        if (metric == null || metric.getMetricType() != MetricType.NUMERIC
                && metric.getMetricType() != MetricType.RATING) {
            return null;
        }

        try {
            return new BigDecimal(metric.getMetricValue().trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private void addRecommendation(
            Analysis analysis,
            List<Recommendation> recommendations,
            String title,
            String description,
            String suggestedAction,
            RecommendationSeverity severity) {

        Recommendation recommendation = new Recommendation();

        recommendation.setAnalysis(analysis);
        recommendation.setTitle(title);
        recommendation.setDescription(description);
        recommendation.setSuggestedAction(suggestedAction);
        recommendation.setSeverity(severity);

        recommendations.add(recommendation);
    }
}
