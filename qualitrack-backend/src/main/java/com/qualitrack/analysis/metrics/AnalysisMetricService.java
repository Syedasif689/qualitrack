package com.qualitrack.analysis.metrics;

import com.qualitrack.dto.response.AnalysisMetricResponse;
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

@Service
public class AnalysisMetricService {

    private final AnalysisMetricRepository metricRepository;
    private final AnalysisRepository analysisRepository;

    public AnalysisMetricService(
            AnalysisMetricRepository metricRepository,
            AnalysisRepository analysisRepository) {
        this.metricRepository = metricRepository;
        this.analysisRepository = analysisRepository;
    }

    @Transactional
    public AnalysisMetricResponse addMetric(
            Long analysisId,
            Long userId,
            String metricKey,
            String metricValue,
            MetricType metricType) {

        Analysis analysis = analysisRepository
                .findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Analysis not found"));

        AnalysisMetric metric = new AnalysisMetric();
        metric.setAnalysis(analysis);
        metric.setMetricKey(metricKey);
        metric.setMetricValue(metricValue);
        metric.setMetricType(metricType);

        return AnalysisMetricResponse.from(
                metricRepository.save(metric));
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
}