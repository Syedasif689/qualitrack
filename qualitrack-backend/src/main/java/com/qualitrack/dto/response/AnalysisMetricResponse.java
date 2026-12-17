package com.qualitrack.dto.response;

import com.qualitrack.entity.AnalysisMetric;
import com.qualitrack.entity.MetricType;

import java.time.LocalDateTime;

public record AnalysisMetricResponse(
        Long id,
        Long analysisId,
        String metricKey,
        String metricValue,
        MetricType metricType,
        LocalDateTime createdAt
) {

    public static AnalysisMetricResponse from(AnalysisMetric metric) {
        return new AnalysisMetricResponse(
                metric.getId(),
                metric.getAnalysis().getId(),
                metric.getMetricKey(),
                metric.getMetricValue(),
                metric.getMetricType(),
                metric.getCreatedAt()
        );
    }
}