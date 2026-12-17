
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

@Service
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
            String repositoryUrl) {

        User user = userRepository.findById(userId)
                .orElseThrow(() ->
                        new RuntimeException("User not found"));

        Analysis analysis = new Analysis();

        analysis.setUser(user);
        analysis.setProjectName(projectName);
        analysis.setSourceType(sourceType);
        analysis.setRepositoryUrl(repositoryUrl);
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

}
