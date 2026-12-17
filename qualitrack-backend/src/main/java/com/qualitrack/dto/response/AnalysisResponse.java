
package com.qualitrack.dto.response;

import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisStatus;
import com.qualitrack.entity.SourceType;

import java.time.LocalDateTime;

public record AnalysisResponse(
        Long id,
        String projectName,
        SourceType sourceType,
        String repositoryUrl,
        AnalysisStatus status,
        String language,
        String sonarProjectKey,
        LocalDateTime createdAt,
        LocalDateTime completedAt
) {
    public static AnalysisResponse from(Analysis analysis) {
        return new AnalysisResponse(
                analysis.getId(),
                analysis.getProjectName(),
                analysis.getSourceType(),
                analysis.getRepositoryUrl(),
                analysis.getStatus(),
                analysis.getLanguage(),
                analysis.getSonarProjectKey(),
                analysis.getCreatedAt(),
                analysis.getCompletedAt()
        );
    }
}
