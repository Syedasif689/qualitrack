
package com.qualitrack.analysis.metrics;

import com.qualitrack.analysis.tools.SonarQubeService;
import com.qualitrack.dto.response.AnalysisMetricResponse;
import com.qualitrack.dto.response.SonarQubeMetricsResponse;
import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisMetric;
import com.qualitrack.entity.MetricType;
import com.qualitrack.repository.AnalysisMetricRepository;
import com.qualitrack.repository.AnalysisRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@Service
public class AnalysisMetricService {

    private final AnalysisMetricRepository metricRepository;
    private final AnalysisRepository analysisRepository;
    private final SonarQubeService sonarQubeService;

    public AnalysisMetricService(
            AnalysisMetricRepository metricRepository,
            AnalysisRepository analysisRepository,
            SonarQubeService sonarQubeService) {

        this.metricRepository = metricRepository;
        this.analysisRepository = analysisRepository;
        this.sonarQubeService = sonarQubeService;
    }

   
@Transactional
public AnalysisMetricResponse addMetric(
        Long analysisId,
        Long userId,
        String metricKey,
        String metricValue,
        MetricType metricType) {

    Analysis analysis = analysisRepository.findByIdAndUserId(analysisId, userId)
            .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Analysis not found"));

    String normalizedKey = metricKey.trim().toUpperCase();

    AnalysisMetric metric = metricRepository
            .findByAnalysisIdAndMetricKey(analysisId, normalizedKey)
            .orElseGet(AnalysisMetric::new);

    metric.setAnalysis(analysis);
    metric.setMetricKey(normalizedKey);
    metric.setMetricValue(metricValue);
    metric.setMetricType(metricType);

    return AnalysisMetricResponse.from(metricRepository.save(metric));
}


    @Transactional(readOnly = true)
    public List<AnalysisMetricResponse> getMetrics(
            Long analysisId, Long userId) {

        Analysis analysis = analysisRepository
                .findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Analysis not found"));

        return metricRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysis.getId())
                .stream()
                .map(AnalysisMetricResponse::from)
                .toList();
    }

    @Transactional
    public void deleteMetrics(Long analysisId, Long userId) {

        Analysis analysis = analysisRepository
                .findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Analysis not found"));

        metricRepository.deleteByAnalysisId(analysis.getId());
    }

    @Transactional
    public List<AnalysisMetricResponse> syncSonarQubeMetrics(
            Long analysisId,
            Long userId,
            String projectKey) {

        Analysis analysis = analysisRepository
                .findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Analysis not found"));

        SonarQubeMetricsResponse sonarResponse =
                sonarQubeService.getProjectMeasures(projectKey);

        Map<String, MetricType> metricTypes = Map.of(
                "bugs", MetricType.NUMERIC,
                "vulnerabilities", MetricType.NUMERIC,
                "code_smells", MetricType.NUMERIC,
                "coverage", MetricType.NUMERIC,
                "duplicated_lines_density", MetricType.NUMERIC,
                "security_rating", MetricType.RATING,
                "reliability_rating", MetricType.RATING,
                "sqale_rating", MetricType.RATING
        );

        for (SonarQubeMetricsResponse.Metric sonarMetric
                : sonarResponse.metrics()) {

            String metricKey = sonarMetric.metric().toUpperCase();

            MetricType metricType = metricTypes.get(
                    sonarMetric.metric());

            if (metricType == null) {
                continue;
            }

            AnalysisMetric metric = metricRepository
                    .findByAnalysisIdAndMetricKey(
                            analysisId, metricKey)
                    .orElseGet(AnalysisMetric::new);

            metric.setAnalysis(analysis);
            metric.setMetricKey(metricKey);
            metric.setMetricValue(sonarMetric.value());
            metric.setMetricType(metricType);

            metricRepository.save(metric);
        }

        return metricRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId)
                .stream()
                .map(AnalysisMetricResponse::from)
                .toList();
    }


    // -----------------------------------------------------
    // WORKER: SYNC SONARCLOUD METRICS
    // -----------------------------------------------------

    @Transactional
    public List<AnalysisMetricResponse> syncSonarQubeMetricsForWorker(
            Long analysisId,
            String projectKey) {

        Analysis analysis = analysisRepository.findById(analysisId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Analysis not found: " + analysisId
                ));

        if (analysis.getSonarProjectKey() == null
                || !analysis.getSonarProjectKey().equals(projectKey)) {
            throw new IllegalStateException(
                    "SonarCloud project key does not match the analysis."
            );
        }

        SonarQubeMetricsResponse sonarResponse =
                sonarQubeService.getProjectMeasures(projectKey);

        Map<String, MetricType> metricTypes = Map.of(
                "bugs", MetricType.NUMERIC,
                "vulnerabilities", MetricType.NUMERIC,
                "code_smells", MetricType.NUMERIC,
                "coverage", MetricType.NUMERIC,
                "duplicated_lines_density", MetricType.NUMERIC,
                "security_rating", MetricType.RATING,
                "reliability_rating", MetricType.RATING,
                "sqale_rating", MetricType.RATING
        );

        for (SonarQubeMetricsResponse.Metric sonarMetric
                : sonarResponse.metrics()) {

            MetricType metricType = metricTypes.get(sonarMetric.metric());

            if (metricType == null) {
                continue;
            }

            String metricKey = sonarMetric.metric().toUpperCase();

            AnalysisMetric metric = metricRepository
                    .findByAnalysisIdAndMetricKey(analysisId, metricKey)
                    .orElseGet(AnalysisMetric::new);

            metric.setAnalysis(analysis);
            metric.setMetricKey(metricKey);
            metric.setMetricValue(sonarMetric.value());
            metric.setMetricType(metricType);

            metricRepository.save(metric);
        }

        return metricRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId)
                .stream()
                .map(AnalysisMetricResponse::from)
                .toList();
    }

}
