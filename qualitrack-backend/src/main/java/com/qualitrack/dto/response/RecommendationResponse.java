package com.qualitrack.dto.response;

import com.qualitrack.entity.Recommendation;
import com.qualitrack.entity.RecommendationSeverity;
import com.qualitrack.entity.RecommendationStatus;

import java.time.LocalDateTime;

public record RecommendationResponse(
        Long id,
        Long analysisId,
        String title,
        String description,
        String suggestedAction,
        RecommendationSeverity severity,
        RecommendationStatus status,
        LocalDateTime createdAt
) {

    public static RecommendationResponse from(
            Recommendation recommendation) {

        return new RecommendationResponse(
                recommendation.getId(),
                recommendation.getAnalysis().getId(),
                recommendation.getTitle(),
                recommendation.getDescription(),
                recommendation.getSuggestedAction(),
                recommendation.getSeverity(),
                recommendation.getStatus(),
                recommendation.getCreatedAt()
        );
    }
}