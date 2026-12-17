
package com.qualitrack.dto.response;

import java.util.List;

public record SonarQubeMetricsResponse(
        String projectKey,
        String projectName,
        List<Metric> metrics
) {

    public record Metric(
            String metric,
            String value,
            boolean bestValue
    ) {}
}
