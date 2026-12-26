
package com.qualitrack.analysis.engine;

import com.qualitrack.analysis.metrics.AnalysisMetricService;
import com.qualitrack.analysis.recommendations.RecommendationService;
import com.qualitrack.analysis.tools.SonarScannerExecutionService;
import com.qualitrack.analysis.tools.SonarTaskStatus;
import com.qualitrack.entity.Analysis;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;


@Component
public class GitHubAnalysisCompletionWorker {

    private static final Logger logger =
            LoggerFactory.getLogger(GitHubAnalysisCompletionWorker.class);

    private static final int MAX_RETRIES = 5;

    private final AnalysisJobService jobService;
    private final AnalysisService analysisService;
    private final SonarScannerExecutionService sonarService;
    private final AnalysisMetricService metricService;
    private final RecommendationService recommendationService;

    public GitHubAnalysisCompletionWorker(
            AnalysisJobService jobService,
            AnalysisService analysisService,
            SonarScannerExecutionService sonarService,
            AnalysisMetricService metricService,
            RecommendationService recommendationService) {

        this.jobService = jobService;
        this.analysisService = analysisService;
        this.sonarService = sonarService;
        this.metricService = metricService;
        this.recommendationService = recommendationService;
    }

    @Scheduled(
            fixedDelayString = "${app.github.completion.fixed-delay-ms:30000}"
    )
    public void completeGitHubAnalyses() {

        List<Analysis> pendingAnalyses =
                jobService.getGitHubAnalysesAwaitingCompletion();

        for (Analysis analysis : pendingAnalyses) {
            processAnalysis(analysis);
        }
    }

    private void processAnalysis(Analysis analysis) {

        Long analysisId = analysis.getId();
        String taskId = analysis.getSonarCeTaskId();
        String projectKey = analysis.getSonarProjectKey();

        try {

            SonarTaskStatus taskStatus =
                    sonarService.checkAnalysisStatus(taskId);

            String status = taskStatus.status();

            // SonarCloud is still processing.
            if ("PENDING".equals(status)
                    || "IN_PROGRESS".equals(status)) {
                return;
            }

            // SonarCloud reported a terminal failure.
            if ("FAILED".equals(status) || "CANCELED".equals(status)) {

                analysisService.failAnalysis(
                        analysisId,
                        "SonarCloud processing ended with status: " + status
                );

                logger.error(
                        "SonarCloud analysis failed. Analysis ID: {}, Status: {}",
                        analysisId,
                        status
                );

                return;
            }

            if (!"SUCCESS".equals(status)) {
                return;
            }

            logger.info(
                    "SonarCloud processing completed for analysis ID: {}",
                    analysisId
            );
           

            // Synchronize SonarCloud metrics.
            metricService.syncSonarQubeMetricsForWorker(
                    analysisId,
                    projectKey
            );

            // Generate quality recommendations.
            recommendationService.generateRecommendationsForWorker(
                    analysisId
            );

            // Mark analysis completed only after both operations succeed.
            analysisService.completeAnalysis(analysisId);

            logger.info(
                    "GitHub analysis completed successfully. ID: {}",
                    analysisId
            );

        } catch (Exception exception) {

            logger.error(
                    "GitHub analysis completion attempt failed for ID: {}",
                    analysisId,
                    exception
            );

            try {

                int retries =
                        analysisService.recordCompletionRetry(analysisId);

                if (retries >= MAX_RETRIES) {

                    analysisService.failAnalysis(
                            analysisId,
                            "Completion failed after "
                                    + MAX_RETRIES
                                    + " attempts: "
                                    + exception.getMessage()
                    );

                    logger.error(
                            "GitHub analysis {} marked FAILED after {} attempts.",
                            analysisId,
                            MAX_RETRIES
                    );

                } else {

                    logger.warn(
                            "GitHub analysis {} will be retried. Attempt: {}/{}",
                            analysisId,
                            retries,
                            MAX_RETRIES
                    );
                }

            } catch (Exception retryException) {

                logger.error(
                        "Could not record completion retry for analysis {}",
                        analysisId,
                        retryException
                );
            }
        }
    }
}
