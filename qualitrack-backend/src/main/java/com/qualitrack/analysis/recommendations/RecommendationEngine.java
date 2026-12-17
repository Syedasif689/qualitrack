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

        List<Recommendation> recommendations =
                new java.util.ArrayList<>();

        checkBugs(analysis, metricMap, recommendations);
        checkCodeSmells(analysis, metricMap, recommendations);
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
                analysis,
                recommendations,
                "Bugs detected in the project",
                "The project contains " + bugs
                        + " reported bugs that may affect software reliability.",
                "Review the reported bugs, identify their root causes, "
                        + "and fix them before the next release.",
                severity
        );
    }

    private void checkCodeSmells(
            Analysis analysis,
            Map<String, AnalysisMetric> metrics,
            List<Recommendation> recommendations) {

        BigDecimal codeSmells =
                getNumericValue(metrics, "CODE_SMELLS");

        if (codeSmells == null
                || codeSmells.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        RecommendationSeverity severity =
                codeSmells.compareTo(BigDecimal.valueOf(50)) >= 0
                        ? RecommendationSeverity.HIGH
                        : RecommendationSeverity.MEDIUM;

        addRecommendation(
                analysis,
                recommendations,
                "Code smells detected",
                "The project contains " + codeSmells
                        + " code smells indicating possible maintainability issues.",
                "Refactor the affected code, remove duplication, "
                        + "and improve readability.",
                severity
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
                analysis,
                recommendations,
                "Quality gate failed",
                "The project's quality gate status is " + value + ".",
                "Review the quality gate conditions and resolve "
                        + "the issues preventing the project from passing.",
                RecommendationSeverity.CRITICAL
        );
    }

    private BigDecimal getNumericValue(
            Map<String, AnalysisMetric> metrics,
            String key) {

        AnalysisMetric metric = metrics.get(key);

        if (metric == null || metric.getMetricType() != MetricType.NUMERIC) {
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