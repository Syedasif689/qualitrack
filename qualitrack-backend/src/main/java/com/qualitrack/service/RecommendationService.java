package com.qualitrack.analysis.recommendations;

import com.qualitrack.dto.response.RecommendationResponse;
import com.qualitrack.entity.*;
import com.qualitrack.repository.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class RecommendationService {

    private final RecommendationRepository recommendationRepository;
    private final AnalysisRepository analysisRepository;
    private final AnalysisMetricRepository metricRepository;
    private final RecommendationEngine recommendationEngine;

    public RecommendationService(
            RecommendationRepository recommendationRepository,
            AnalysisRepository analysisRepository,
            AnalysisMetricRepository metricRepository,
            RecommendationEngine recommendationEngine) {

        this.recommendationRepository = recommendationRepository;
        this.analysisRepository = analysisRepository;
        this.metricRepository = metricRepository;
        this.recommendationEngine = recommendationEngine;
    }

    @Transactional
    public List<RecommendationResponse> generateRecommendations(
            Long analysisId, Long userId) {

        Analysis analysis = getAnalysis(analysisId, userId);

        // Remove previously generated recommendations.
        recommendationRepository.deleteByAnalysisId(analysisId);

        // Load metrics belonging to this analysis.
        List<AnalysisMetric> metrics =
                metricRepository.findByAnalysisIdOrderByCreatedAtDesc(
                        analysisId);

        // Generate recommendations using predefined rules.
        List<Recommendation> recommendations =
                recommendationEngine.generateRecommendations(
                        analysis, metrics);

        // Save generated recommendations.
        return recommendationRepository.saveAll(recommendations)
                .stream()
                .map(RecommendationResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RecommendationResponse> getRecommendations(
            Long analysisId, Long userId) {

        getAnalysis(analysisId, userId);

        return recommendationRepository
                .findByAnalysisIdOrderByCreatedAtDesc(analysisId)
                .stream()
                .map(RecommendationResponse::from)
                .toList();
    }

    @Transactional
    public RecommendationResponse updateStatus(
            Long recommendationId,
            Long analysisId,
            Long userId,
            RecommendationStatus status) {

        getAnalysis(analysisId, userId);

        Recommendation recommendation = recommendationRepository
                .findById(recommendationId)
                .filter(item ->
                        item.getAnalysis().getId().equals(analysisId))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Recommendation not found"));

        recommendation.setStatus(status);

        return RecommendationResponse.from(
                recommendationRepository.save(recommendation));
    }

    @Transactional
    public void deleteRecommendations(Long analysisId, Long userId) {

        getAnalysis(analysisId, userId);

        recommendationRepository.deleteByAnalysisId(analysisId);
    }

    private Analysis getAnalysis(Long analysisId, Long userId) {

        return analysisRepository.findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Analysis not found"));
    }
}