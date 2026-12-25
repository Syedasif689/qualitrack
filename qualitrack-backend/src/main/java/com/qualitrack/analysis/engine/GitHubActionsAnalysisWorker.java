
package com.qualitrack.analysis.engine;

import com.qualitrack.analysis.tools.GitHubActionsDispatchService;
import com.qualitrack.analysis.tools.SonarScannerExecutionService;
import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.SourceType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class GitHubActionsAnalysisWorker {

    private static final Logger logger =
            LoggerFactory.getLogger(GitHubActionsAnalysisWorker.class);

    private final AnalysisJobService jobService;
    private final AnalysisService analysisService;
    private final SonarScannerExecutionService sonarService;
    private final GitHubActionsDispatchService dispatchService;

    public GitHubActionsAnalysisWorker(
            AnalysisJobService jobService,
            AnalysisService analysisService,
            SonarScannerExecutionService sonarService,
            GitHubActionsDispatchService dispatchService) {

        this.jobService = jobService;
        this.analysisService = analysisService;
        this.sonarService = sonarService;
        this.dispatchService = dispatchService;
    }

    @Scheduled(
            fixedDelayString =
                    "${app.github.worker.fixed-delay-ms:10000}"
    )
    public void dispatchNextAnalysis() {

        Optional<Long> claimed =
                jobService.claimNextGitHubAnalysis();

        if (claimed.isEmpty()) {
            return;
        }

        Long analysisId = claimed.get();

        try {
            Analysis analysis =
                    jobService.getClaimedAnalysis(analysisId);

            if (analysis.getSourceType() != SourceType.GITHUB) {
                throw new IllegalStateException(
                        "Only GitHub repositories are supported."
                );
            }

            if (!analysis.isPublicAnalysisConsent()) {
                throw new IllegalStateException(
                        "Public analysis consent is missing."
                );
            }

            String projectKey = sonarService.generateProjectKey(
                    analysis.getUser().getId(),
                    analysis.getRepositoryUrl()
            );

            sonarService.createSonarProject(
                    projectKey,
                    analysis.getProjectName()
            );

            analysisService.prepareForGitHubActions(
                    analysisId,
                    projectKey
            );

            dispatchService.dispatchAnalysis(
                    analysisId,
                    analysis.getRepositoryUrl(),
                    projectKey,
                    analysis.getProjectName()
            );

            logger.info(
                    "GitHub Actions workflow dispatched for analysis ID: {}",
                    analysisId
            );

        } catch (Exception exception) {

            logger.error(
                    "GitHub Actions dispatch failed for analysis ID: {}",
                    analysisId,
                    exception
            );

            try {
                analysisService.failAnalysis(
                        analysisId,
                        "GitHub Actions dispatch failed: "
                                + exception.getMessage()
                );
            } catch (Exception failureException) {
                logger.error(
                        "Could not mark analysis as FAILED: {}",
                        analysisId,
                        failureException
                );
            }
        }
    }
}
