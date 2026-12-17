
package com.qualitrack.analysis.tools;

import com.qualitrack.dto.response.SonarQubeMetricsResponse;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class SonarQubeService {

    private final RestClient sonarQubeRestClient;

    public SonarQubeService(RestClient sonarQubeRestClient) {
        this.sonarQubeRestClient = sonarQubeRestClient;
    }

    public Map getProjectDetails(String projectKey) {

        return sonarQubeRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/projects/search")
                        .queryParam("projects", projectKey)
                        .build())
                .retrieve()
                .body(Map.class);
    }

    public SonarQubeMetricsResponse getProjectMeasures(String projectKey) {

        Map response = sonarQubeRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/measures/component")
                        .queryParam("component", projectKey)
                        .queryParam("metricKeys",
                                "bugs,vulnerabilities,code_smells,coverage,duplicated_lines_density,security_rating,reliability_rating,sqale_rating")
                        .build())
                .retrieve()
                .body(Map.class);

        Map component = (Map) response.get("component");

        List<Map<String, Object>> rawMeasures =
                (List<Map<String, Object>>) component.get("measures");

        List<SonarQubeMetricsResponse.Metric> metrics =
                rawMeasures.stream()
                        .map(item -> new SonarQubeMetricsResponse.Metric(
                                (String) item.get("metric"),
                                (String) item.get("value"),
                                Boolean.TRUE.equals(item.get("bestValue"))
                        ))
                        .toList();

        return new SonarQubeMetricsResponse(
                (String) component.get("key"),
                (String) component.get("name"),
                metrics
        );
    }
}
