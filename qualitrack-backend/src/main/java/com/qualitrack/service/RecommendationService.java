
package com.qualitrack.analysis.recommendations;

import com.qualitrack.dto.response.RecommendationResponse;
import com.qualitrack.entity.*;
import com.qualitrack.repository.*;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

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

    // -----------------------------------------------------
    // GENERATE OR UPDATE RECOMMENDATIONS
    // -----------------------------------------------------

    @Transactional
    public List<RecommendationResponse> generateRecommendations(
            Long analysisId, Long userId) {

        Analysis analysis = getAnalysis(analysisId, userId);

        // Load existing recommendations.
        List<Recommendation> existingRecommendations =
                recommendationRepository
                        .findByAnalysisIdOrderByCreatedAtDesc(analysisId);

        // Match existing recommendations using their titles.
        Map<String, Recommendation> existingMap = new HashMap<>();

        for (Recommendation existing : existingRecommendations) {

            String key = normalizeTitle(existing.getTitle());

            existingMap.put(key, existing);
        }

        // Load latest stored metrics.
        List<AnalysisMetric> metrics =
                metricRepository.findByAnalysisIdOrderByCreatedAtDesc(
                        analysisId);

        // Generate recommendations using predefined rules.
        List<Recommendation> generatedRecommendations =
                recommendationEngine.generateRecommendations(
                        analysis, metrics);

        List<Recommendation> finalRecommendations =
                new ArrayList<>();

        Set<String> generatedTitles = new HashSet<>();

        for (Recommendation generated : generatedRecommendations) {

            String key = normalizeTitle(generated.getTitle());

            // Prevent duplicate generated recommendations.
            if (!generatedTitles.add(key)) {
                continue;
            }

            Recommendation existing = existingMap.get(key);

            if (existing != null) {

                // Update recommendation details.
                existing.setDescription(generated.getDescription());

                existing.setSuggestedAction(
                        generated.getSuggestedAction());

                existing.setSeverity(generated.getSeverity());

                // IMPORTANT:
                // Preserve the existing recommendation status.
                // Do not reset RESOLVED or IN_PROGRESS to OPEN.

                finalRecommendations.add(existing);

            } else {

                // New recommendation.
                generated.setAnalysis(analysis);

                finalRecommendations.add(generated);
            }
        }

        // Remove recommendations that are no longer generated.
        for (Recommendation existing : existingRecommendations) {

            String key = normalizeTitle(existing.getTitle());

            if (!generatedTitles.contains(key)) {
                recommendationRepository.delete(existing);
            }
        }

        // Save updated and newly generated recommendations.
        return recommendationRepository.saveAll(finalRecommendations)
                .stream()
                .map(RecommendationResponse::from)
                .toList();
    }

    // -----------------------------------------------------
    // GET RECOMMENDATIONS
    // -----------------------------------------------------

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

    // -----------------------------------------------------
    // UPDATE RECOMMENDATION STATUS
    // -----------------------------------------------------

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

    // -----------------------------------------------------
    // DELETE RECOMMENDATIONS
    // -----------------------------------------------------

    @Transactional
    public void deleteRecommendations(Long analysisId, Long userId) {

        getAnalysis(analysisId, userId);

        recommendationRepository.deleteByAnalysisId(analysisId);
    }

    // -----------------------------------------------------
    // NORMALIZE TITLE FOR MATCHING
    // -----------------------------------------------------

    private String normalizeTitle(String title) {

        return title == null
                ? ""
                : title.trim().toLowerCase();
    }

    // -----------------------------------------------------
    // VERIFY ANALYSIS OWNERSHIP
    // -----------------------------------------------------

    private Analysis getAnalysis(Long analysisId, Long userId) {

        return analysisRepository.findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Analysis not found"));
    }

// -----------------------------------------------------
// WORKER: GENERATE RECOMMENDATIONS
// -----------------------------------------------------

@Transactional
public List<RecommendationResponse> generateRecommendationsForWorker(
        Long analysisId) {

    Analysis analysis = analysisRepository.findById(analysisId)
            .orElseThrow(() -> new IllegalArgumentException(
                    "Analysis not found: " + analysisId
            ));

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Recommendations can only be generated for RUNNING analyses."
        );
    }

    List<Recommendation> existingRecommendations =
            recommendationRepository
                    .findByAnalysisIdOrderByCreatedAtDesc(analysisId);

    Map<String, Recommendation> existingMap = new HashMap<>();

    for (Recommendation existing : existingRecommendations) {
        existingMap.put(
                normalizeTitle(existing.getTitle()),
                existing
        );
    }

    List<AnalysisMetric> metrics =
            metricRepository.findByAnalysisIdOrderByCreatedAtDesc(
                    analysisId
            );

    List<Recommendation> generatedRecommendations =
            recommendationEngine.generateRecommendations(
                    analysis, metrics
            );

    List<Recommendation> finalRecommendations = new ArrayList<>();
    Set<String> generatedTitles = new HashSet<>();

    for (Recommendation generated : generatedRecommendations) {

        String key = normalizeTitle(generated.getTitle());

        if (!generatedTitles.add(key)) {
            continue;
        }

        Recommendation existing = existingMap.get(key);

        if (existing != null) {

            existing.setDescription(generated.getDescription());
            existing.setSuggestedAction(generated.getSuggestedAction());
            existing.setSeverity(generated.getSeverity());

            finalRecommendations.add(existing);

        } else {

            generated.setAnalysis(analysis);
            finalRecommendations.add(generated);
        }
    }

    for (Recommendation existing : existingRecommendations) {

        String key = normalizeTitle(existing.getTitle());

        if (!generatedTitles.contains(key)) {
            recommendationRepository.delete(existing);
        }
    }

    return recommendationRepository.saveAll(finalRecommendations)
            .stream()
            .map(RecommendationResponse::from)
            .toList();
}

}
