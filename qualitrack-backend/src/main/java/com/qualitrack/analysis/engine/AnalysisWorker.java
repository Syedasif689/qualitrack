
package com.qualitrack.analysis.engine;

import com.qualitrack.analysis.metrics.AnalysisMetricService;
import com.qualitrack.analysis.recommendations.RecommendationService;
import com.qualitrack.analysis.tools.SonarScannerExecutionService;
import com.qualitrack.analysis.engine.AnalysisService;
import com.qualitrack.entity.Analysis;
import com.qualitrack.entity.SourceType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.util.Comparator;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class AnalysisWorker {

    private static final Logger logger =
            LoggerFactory.getLogger(AnalysisWorker.class);

    private final AnalysisJobService jobService;
    private final AnalysisService analysisService;
    private final RepositoryPreparationService preparationService;
    private final RepositoryProcessingService processingService;
    private final SonarScannerExecutionService scannerService;
    private final AnalysisMetricService metricService;
    private final RecommendationService recommendationService;

    public AnalysisWorker(
            AnalysisJobService jobService,
            AnalysisService analysisService,
            RepositoryPreparationService preparationService,
            RepositoryProcessingService processingService,
            SonarScannerExecutionService scannerService,
            AnalysisMetricService metricService,
            RecommendationService recommendationService) {

        this.jobService = jobService;
        this.analysisService = analysisService;
        this.preparationService = preparationService;
        this.processingService = processingService;
        this.scannerService = scannerService;
        this.metricService = metricService;
        this.recommendationService = recommendationService;
    }

    // -----------------------------------------------------
    // SCHEDULED WORKER
    // -----------------------------------------------------

    @Scheduled(
            fixedDelayString =
                    "${app.analysis.worker.fixed-delay-ms:10000}"
    )
    public void processNextAnalysis() {

        Optional<Long> claimedAnalysis =
                jobService.claimNextAnalysis();

        if (claimedAnalysis.isEmpty()) {
            return;
        }

        Long analysisId = claimedAnalysis.get();

        logger.info(
                "Worker claimed analysis ID: {}",
                analysisId
        );

        processAnalysis(analysisId);
    }

    // -----------------------------------------------------
    // PROCESS ANALYSIS
    // -----------------------------------------------------

    private void processAnalysis(Long analysisId) {

        Path workspace = null;

        try {

            Analysis analysis =
                    analysisService.getAnalysisForWorker(analysisId);

            if (analysis.getSourceType() != SourceType.GITHUB) {
                throw new IllegalStateException(
                        "ZIP analysis processing is not available yet. "
                        + "Please submit a GitHub repository."
                );
            }

            if (!analysis.isPublicAnalysisConsent()) {
                throw new IllegalStateException(
                        "Public analysis consent is missing."
                );
            }

            // 1. Prepare repository and detect languages.

            RepositoryPreparationService.PreparedRepository prepared =
                    preparationService.prepareGitHub(
                            analysis.getRepositoryUrl()
                    );

            workspace = prepared.workspace();

            Map<String, Integer> languages =
                    prepared.languages();

            String detectedLanguages = languages.entrySet()
                    .stream()
                    .sorted(
                            Map.Entry.<String, Integer>comparingByValue()
                                    .reversed()
                    )
                    .map(Map.Entry::getKey)
                    .collect(Collectors.joining(", "));

            // 2. Generate a unique SonarCloud project key.

            String projectKey =
        scannerService.generateProjectKey(
                analysis.getUser().getId(),
                analysis.getRepositoryUrl()
        );

            // 3. Create SonarCloud project.

            scannerService.createSonarProject(
                    projectKey,
                    analysis.getProjectName()
            );

            // 4. Execute SonarScanner.

            Path reportTaskFile = scannerService.executeScan(
                    workspace,
                    projectKey,
                    analysis.getProjectName()
            );

            // 5. Wait for SonarCloud processing.

            String taskId =
                    scannerService.extractTaskId(reportTaskFile);

            scannerService.waitForAnalysis(taskId);

            // 6. Save analysis results.

            analysisService.saveAnalysisResults(
                    analysisId,
                    detectedLanguages,
                    projectKey
            );

            // 7. Synchronize SonarCloud metrics.

            metricService.syncSonarQubeMetricsForWorker(
                    analysisId,
                    projectKey
            );

            // 8. Generate recommendations.

            recommendationService
                    .generateRecommendationsForWorker(analysisId);

            // 9. Complete analysis.

            analysisService.completeAnalysis(analysisId);

            logger.info(
                    "Analysis completed successfully. ID: {}",
                    analysisId
            );

        } catch (InterruptedException exception) {

            Thread.currentThread().interrupt();

            failAnalysis(
                    analysisId,
                    "Analysis worker was interrupted."
            );

        } catch (Exception exception) {

            logger.error(
                    "Analysis failed. ID: {}",
                    analysisId,
                    exception
            );

            failAnalysis(
                    analysisId,
                    exception.getMessage()
            );

        } finally {

            // 10. Always clean up temporary repository files.

            if (workspace != null) {

                try {
                    processingService.deleteWorkspace(workspace);

                    logger.info(
                            "Workspace cleaned for analysis ID: {}",
                            analysisId
                    );

                } catch (Exception exception) {

                    logger.error(
                            "Workspace cleanup failed for analysis ID: {}",
                            analysisId,
                            exception
                    );
                }
            }
        }
    }

    // -----------------------------------------------------
    // FAILURE HANDLING
    // -----------------------------------------------------

    private void failAnalysis(Long analysisId, String reason) {

        try {

            analysisService.failAnalysis(
                    analysisId,
                    reason
            );

            logger.error(
                    "Analysis marked FAILED. ID: {}",
                    analysisId
            );

        } catch (Exception exception) {

            logger.error(
                    "Unable to mark analysis as FAILED. ID: {}",
                    analysisId,
                    exception
            );
        }
    }
}
