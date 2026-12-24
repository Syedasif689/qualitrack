
package com.qualitrack.service;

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

@Service("analysisService")
public class AnalysisService {

    private final AnalysisRepository analysisRepository;
    private final UserRepository userRepository;

    public AnalysisService(
            AnalysisRepository analysisRepository,
            UserRepository userRepository) {

        this.analysisRepository = analysisRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public Analysis createGitHubAnalysis(
            Long userId,
            String projectName,
            String repositoryUrl) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "User not found"
                ));

        Analysis analysis = new Analysis();

        analysis.setUser(user);
        analysis.setProjectName(projectName.trim());
        analysis.setSourceType(SourceType.GITHUB);
        analysis.setRepositoryUrl(repositoryUrl.trim());
        analysis.setStatus(AnalysisStatus.PENDING);

        return analysisRepository.save(analysis);
    }

    @Transactional(readOnly = true)
    public java.util.List<Analysis> getUserAnalyses(Long userId) {

        return analysisRepository
                .findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional(readOnly = true)
    public Analysis getAnalysis(Long analysisId, Long userId) {

        return analysisRepository
                .findByIdAndUserId(analysisId, userId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Analysis not found"
                ));
    }


// -----------------------------------------------------
// WORKER: GET ANALYSIS BY ID
// -----------------------------------------------------

@Transactional(readOnly = true)
public Analysis getAnalysisForWorker(Long analysisId) {

    return analysisRepository.findById(analysisId)
            .orElseThrow(() ->
                    new IllegalArgumentException(
                            "Analysis not found: " + analysisId
                    ));
}

// -----------------------------------------------------
// WORKER: SAVE ANALYSIS RESULTS
// -----------------------------------------------------

@Transactional
public void saveAnalysisResults(
        Long analysisId,
        String language,
        String sonarProjectKey) {

    Analysis analysis = getAnalysisForWorker(analysisId);

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Analysis is not in RUNNING state."
        );
    }

    analysis.setLanguage(language);
    analysis.setSonarProjectKey(sonarProjectKey);

    analysisRepository.save(analysis);
}

// -----------------------------------------------------
// WORKER: COMPLETE ANALYSIS
// -----------------------------------------------------

@Transactional
public void completeAnalysis(Long analysisId) {

    Analysis analysis = getAnalysisForWorker(analysisId);

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Only RUNNING analyses can be completed."
        );
    }

    analysis.setStatus(AnalysisStatus.COMPLETED);
    analysis.setCompletedAt(
            java.time.LocalDateTime.now()
    );
    analysis.setFailureReason(null);

    analysisRepository.save(analysis);
}

// -----------------------------------------------------
// WORKER: FAIL ANALYSIS
// -----------------------------------------------------

@Transactional
public void failAnalysis(Long analysisId, String reason) {

    Analysis analysis = getAnalysisForWorker(analysisId);

    if (analysis.getStatus() != AnalysisStatus.RUNNING) {
        throw new IllegalStateException(
                "Only RUNNING analyses can be failed."
        );
    }

    analysis.setStatus(AnalysisStatus.FAILED);
    analysis.setCompletedAt(
            java.time.LocalDateTime.now()
    );

    analysis.setFailureReason(
            reason == null || reason.isBlank()
                    ? "Analysis failed due to an unexpected error."
                    : reason.substring(0, Math.min(reason.length(), 2000))
    );

    analysisRepository.save(analysis);
}

}
