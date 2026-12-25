
package com.qualitrack.analysis.engine;

import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.AnalysisStatus;
import com.qualitrack.entity.SourceType;
import com.qualitrack.entity.User;
import com.qualitrack.repository.AnalysisRepository;
import com.qualitrack.repository.UserRepository;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import com.qualitrack.dto.response.AnalysisStatisticsResponse;
import java.time.LocalDateTime;

@Service("analysisEngineService")
public class AnalysisService {

    private final AnalysisRepository analysisRepository;
    private final UserRepository userRepository;

    public AnalysisService(
            AnalysisRepository analysisRepository,
            UserRepository userRepository) {

        this.analysisRepository = analysisRepository;
        this.userRepository = userRepository;
    }

    // CREATE ANALYSIS
    @Transactional
    public Analysis createAnalysis(
            Long userId,
            String projectName,
            SourceType sourceType,
           String repositoryUrl,
           Boolean publicAnalysisConsent) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        Analysis analysis = new Analysis();

        analysis.setUser(user);
        analysis.setProjectName(projectName);
        analysis.setSourceType(sourceType);
        analysis.setRepositoryUrl(repositoryUrl);
        analysis.setPublicAnalysisConsent(publicAnalysisConsent);
        analysis.setStatus(AnalysisStatus.PENDING);

        return analysisRepository.save(analysis);
    }

    // UPDATE ANALYSIS STATUS
    @Transactional
    public Analysis updateStatus(
            Long analysisId,
            Long userId,
            AnalysisStatus newStatus) {

        Analysis analysis = analysisRepository
                .findByIdAndUserId(analysisId, userId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Analysis not found"
                        ));

        AnalysisStatus currentStatus = analysis.getStatus();

        boolean validTransition =
                (currentStatus == AnalysisStatus.PENDING
                        && newStatus == AnalysisStatus.RUNNING)
                ||
                (currentStatus == AnalysisStatus.RUNNING
                        && (newStatus == AnalysisStatus.COMPLETED
                        || newStatus == AnalysisStatus.FAILED));

        if (!validTransition) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid status transition: "
                            + currentStatus + " -> " + newStatus
            );
        }

        analysis.setStatus(newStatus);

        if (newStatus == AnalysisStatus.COMPLETED
                || newStatus == AnalysisStatus.FAILED) {

            analysis.setCompletedAt(
                    java.time.LocalDateTime.now()
            );
        }

        return analysisRepository.save(analysis);
    }

@Transactional(readOnly = true)
public AnalysisStatisticsResponse getStatistics(Long userId) {

    long total = analysisRepository.countByUserId(userId);

    long pending = analysisRepository.countByUserIdAndStatus(
            userId, AnalysisStatus.PENDING
    );

    long running = analysisRepository.countByUserIdAndStatus(
            userId, AnalysisStatus.RUNNING
    );

    long completed = analysisRepository.countByUserIdAndStatus(
            userId, AnalysisStatus.COMPLETED
    );

    long failed = analysisRepository.countByUserIdAndStatus(
            userId, AnalysisStatus.FAILED
    );

    long finished = completed + failed;

    double successRate = finished == 0
            ? 0.0
            : Math.round((completed * 10000.0) / finished) / 100.0;

    return new AnalysisStatisticsResponse(
            total,
            pending,
            running,
            completed,
            failed,
            successRate
    );
}

// GET ANALYSIS FOR BACKGROUND WORKER
@Transactional(readOnly = true)
public Analysis getAnalysisForWorker(Long analysisId) {

    return analysisRepository.findByIdWithUser(analysisId)
            .orElseThrow(() ->
                    new IllegalArgumentException(
                            "Analysis not found: " + analysisId
                    ));
}


// SAVE ANALYSIS RESULTS
@Transactional
public void saveAnalysisResults(
        Long analysisId,
        String language,
        String sonarProjectKey) {

    Analysis analysis = getAnalysisForWorker(analysisId);

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Analysis must be RUNNING before saving results."
        );
    }

    analysis.setLanguage(language);
    analysis.setSonarProjectKey(sonarProjectKey);

    analysisRepository.save(analysis);
}


// PREPARE ANALYSIS FOR GITHUB ACTIONS
@Transactional
public void prepareForGitHubActions(
        Long analysisId,
        String sonarProjectKey) {

    Analysis analysis = getAnalysisForWorker(analysisId);

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Analysis must be RUNNING before GitHub Actions dispatch."
        );
    }

    analysis.setSonarProjectKey(sonarProjectKey);

    analysisRepository.save(analysis);
}

// SAVE GITHUB ACTIONS SONARCLOUD TASK ID
@Transactional
public void saveSonarTaskId(
        Long analysisId,
        String taskId,
        String projectKey) {

    Analysis analysis = getAnalysisForWorker(analysisId);

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Analysis must be RUNNING before saving SonarCloud task ID."
        );
    }

    if (taskId == null || taskId.isBlank()
            || projectKey == null
            || !projectKey.equals(analysis.getSonarProjectKey())) {
        throw new IllegalArgumentException(
                "Invalid SonarCloud task information."
        );
    }

    analysis.setSonarCeTaskId(taskId);

    analysisRepository.save(analysis);
}
// RECORD TEMPORARY COMPLETION FAILURE
@Transactional
public int recordCompletionRetry(Long analysisId) {

    Analysis analysis = getAnalysisForWorker(analysisId);

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Analysis must be RUNNING before recording a retry."
        );
    }

    int retries = analysis.getCompletionRetryCount() == null
            ? 0
            : analysis.getCompletionRetryCount();

    retries++;

    analysis.setCompletionRetryCount(retries);
    analysisRepository.save(analysis);

    return retries;
}

// MARK ANALYSIS AS COMPLETED
@Transactional
public void completeAnalysis(Long analysisId) {

    Analysis analysis = getAnalysisForWorker(analysisId);

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Analysis must be RUNNING before completion."
        );
    }

    analysis.setStatus(AnalysisStatus.COMPLETED);
    analysis.setCompletedAt(LocalDateTime.now());
    analysis.setFailureReason(null);
    analysis.setCompletionRetryCount(0);

    analysisRepository.save(analysis);
}


// MARK ANALYSIS AS FAILED
@Transactional
public void failAnalysis(Long analysisId, String reason) {

    Analysis analysis = getAnalysisForWorker(analysisId);

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Analysis must be RUNNING before marking it FAILED."
        );
    }

    analysis.setStatus(AnalysisStatus.FAILED);
    analysis.setCompletedAt(LocalDateTime.now());

    analysis.setFailureReason(
            reason == null || reason.isBlank()
                    ? "Analysis failed due to an unexpected error."
                    : reason.substring(0, Math.min(reason.length(), 2000))
    );

    analysisRepository.save(analysis);
}

}
