
package com.qualitrack.dto.response;

public record AnalysisStatisticsResponse(
        long totalAnalyses,
        long pendingAnalyses,
        long runningAnalyses,
        long completedAnalyses,
        long failedAnalyses,
        double successRate
) {}
