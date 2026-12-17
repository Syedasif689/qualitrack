package com.qualitrack.repository;

import com.qualitrack.entity.Recommendation;
import com.qualitrack.entity.RecommendationStatus;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RecommendationRepository
        extends JpaRepository<Recommendation, Long> {

    List<Recommendation> findByAnalysisIdOrderByCreatedAtDesc(Long analysisId);

    long countByAnalysisId(Long analysisId);

    long countByAnalysisIdAndStatus(
            Long analysisId,
            RecommendationStatus status
    );

    void deleteByAnalysisId(Long analysisId);
}