
package com.qualitrack.analysis.tools;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.TimeUnit;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.List;
import org.springframework.web.client.RestClientResponseException;

@Service
public class SonarScannerExecutionService {

    private static final Logger logger =
            LoggerFactory.getLogger(SonarScannerExecutionService.class);

    @Value("${app.sonar.organization}")
    private String sonarOrganization;

    @Value("${app.sonar.token}")
    private String sonarToken;

    @Value("${app.sonar.scanner.command:sonar-scanner}")
    private String scannerCommand;

    private static final long SCAN_TIMEOUT_MINUTES = 15;

    private final RestClient sonarQubeRestClient;

    public SonarScannerExecutionService(
            RestClient sonarQubeRestClient) {
        this.sonarQubeRestClient = sonarQubeRestClient;
    }

    public String generateProjectKey(Long userId, String repositoryUrl) {

    if (userId == null || userId <= 0) {
        throw new IllegalArgumentException("Invalid user ID.");
    }

    if (repositoryUrl == null || repositoryUrl.isBlank()) {
        throw new IllegalArgumentException("Repository URL is required.");
    }

    String normalizedRepository = repositoryUrl
            .trim()
            .replaceAll("/+$", "")
            .replaceFirst("(?i)\\.git$", "")
            .toLowerCase(Locale.ROOT);

    try {

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        byte[] hash = digest.digest(
                normalizedRepository.getBytes(StandardCharsets.UTF_8)
        );

        String repositoryHash =
                HexFormat.of().formatHex(hash, 0, 16);

        return sonarOrganization
                + "_qualitrack_u"
                + userId
                + "_"
                + repositoryHash;

    } catch (NoSuchAlgorithmException exception) {

        throw new IllegalStateException(
                "Unable to generate repository project key.",
                exception
        );
    }
}

    public void createSonarProject(
            String projectKey,
            String projectName) {

        Map response = sonarQubeRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/projects/search")
                        .queryParam("organization", sonarOrganization)
                        .queryParam("projects", projectKey)
                        .build())
                .retrieve()
                .body(Map.class);

        if (response != null) {

            Object componentsObject = response.get("components");

            if (componentsObject instanceof java.util.List<?> components
                    && !components.isEmpty()) {

                logger.info(
                        "SonarCloud project already exists: {}",
                        projectKey
                );

                return;
            }
        }

        sonarQubeRestClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/projects/create")
                        .queryParam("organization", sonarOrganization)
                        .queryParam("project", projectKey)
                        .queryParam("name", projectName)
                        .queryParam("visibility", "public")
                        .build())
                .retrieve()
                .body(Map.class);

        logger.info(
                "SonarCloud project created: {}",
                projectKey
        );
    }


public void alignMainBranch(
        String projectKey,
        String defaultBranch) {

    if (projectKey == null || projectKey.isBlank()
            || defaultBranch == null || defaultBranch.isBlank()) {
        throw new IllegalArgumentException(
                "Project key and default branch are required."
        );
    }

    logger.info(
            "Aligning SonarCloud main branch. Project: {}, GitHub default: {}",
            projectKey,
            defaultBranch
    );

    List<?> branches = getProjectBranches(projectKey);

    String currentMainBranch = null;

    for (Object item : branches) {
        if (!(item instanceof Map<?, ?> branch)) {
            continue;
        }

        String name = String.valueOf(branch.get("name"));

        if (Boolean.TRUE.equals(branch.get("isMain"))) {
            currentMainBranch = name;
            break;
        }
    }

    if (currentMainBranch == null) {
        throw new IllegalStateException(
                "SonarCloud main branch was not found for project: "
                        + projectKey
        );
    }

    if (defaultBranch.equals(currentMainBranch)) {
        logger.info(
                "SonarCloud main branch already matches GitHub default: {}",
                defaultBranch
        );
        return;
    }

    try {
        renameMainBranch(projectKey, defaultBranch);

    } catch (RestClientResponseException exception) {

        String errorBody = exception.getResponseBodyAsString();

        boolean branchConflict =
                errorBody != null
                        && errorBody.toLowerCase(Locale.ROOT)
                        .contains("already exists");

        if (!branchConflict) {
            throw new IllegalStateException(
                    "Could not rename SonarCloud main branch. "
                            + "HTTP status: " + exception.getStatusCode()
                            + ", response: " + errorBody,
                    exception
            );
        }

        logger.warn(
                "SonarCloud branch {} already exists. Checking whether "
                        + "it is safe to remove the conflicting branch.",
                defaultBranch
        );

        List<?> refreshedBranches = getProjectBranches(projectKey);

        boolean targetBranchExists = false;
        boolean targetBranchIsMain = false;

        for (Object item : refreshedBranches) {
            if (!(item instanceof Map<?, ?> branch)) {
                continue;
            }

            if (defaultBranch.equals(
                    String.valueOf(branch.get("name")))) {

                targetBranchExists = true;
                targetBranchIsMain =
                        Boolean.TRUE.equals(branch.get("isMain"));

                break;
            }
        }

        if (!targetBranchExists) {
            throw new IllegalStateException(
                    "SonarCloud reported a branch conflict, but the "
                            + "target branch was not found. No branch deleted.",
                    exception
            );
        }

        if (targetBranchIsMain) {
            throw new IllegalStateException(
                    "The target branch is already marked as main. "
                            + "Refusing to delete it.",
                    exception
            );
        }

        // Delete only the verified non-main conflicting branch.
        sonarQubeRestClient.post()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/project_branches/delete")
                        .queryParam("project", projectKey)
                        .queryParam("branch", defaultBranch)
                        .build())
                .retrieve()
                .toBodilessEntity();

        logger.info(
                "Deleted conflicting non-main SonarCloud branch: {}",
                defaultBranch
        );

        // Retry the main branch rename.
        renameMainBranch(projectKey, defaultBranch);
    }

    // Verify the final SonarCloud main branch.
    List<?> finalBranches = getProjectBranches(projectKey);

    boolean alignmentVerified = false;

    for (Object item : finalBranches) {
        if (!(item instanceof Map<?, ?> branch)) {
            continue;
        }

        if (Boolean.TRUE.equals(branch.get("isMain"))
                && defaultBranch.equals(
                        String.valueOf(branch.get("name")))) {

            alignmentVerified = true;
            break;
        }
    }

    if (!alignmentVerified) {
        throw new IllegalStateException(
                "SonarCloud main branch alignment could not be verified. "
                        + "Expected: " + defaultBranch
        );
    }

    logger.info(
            "SonarCloud main branch successfully aligned and verified: {}",
            defaultBranch
    );
}

private List<?> getProjectBranches(String projectKey) {

    Map response = sonarQubeRestClient.get()
            .uri(uriBuilder -> uriBuilder
                    .path("/api/project_branches/list")
                    .queryParam("project", projectKey)
                    .build())
            .retrieve()
            .body(Map.class);

    if (response == null
            || !(response.get("branches") instanceof List<?> branches)) {

        throw new IllegalStateException(
                "Could not retrieve SonarCloud branches for project: "
                        + projectKey
        );
    }

    return branches;
}

private void renameMainBranch(
        String projectKey,
        String branchName) {

    sonarQubeRestClient.post()
            .uri(uriBuilder -> uriBuilder
                    .path("/api/project_branches/rename")
                    .queryParam("project", projectKey)
                    .queryParam("name", branchName)
                    .build())
            .retrieve()
            .toBodilessEntity();
}


    public Path executeScan(
            Path workspace,
            String projectKey,
            String projectName)
            throws IOException, InterruptedException {

        if (sonarToken == null || sonarToken.isBlank()) {
            throw new IOException(
                    "SonarCloud token is not configured."
            );
        }

        if (workspace == null
                || !java.nio.file.Files.isDirectory(workspace)) {
            throw new IOException(
                    "Repository workspace does not exist."
            );
        }

       Path diagnosticDirectory = Path.of(
        System.getProperty("user.home"),
        "qualitrack-diagnostics"
);

java.nio.file.Files.createDirectories(diagnosticDirectory);

Path logFile = diagnosticDirectory.resolve(
        "analysis-" + projectKey + "-"
                + System.currentTimeMillis() + ".log"
);
        ProcessBuilder processBuilder;

        if (System.getProperty("os.name")
                .toLowerCase()
                .contains("win")) {

            processBuilder = new ProcessBuilder(
        "cmd.exe",
        "/c",
        scannerCommand,
        "-Dsonar.host.url=https://sonarcloud.io",
        "-Dsonar.organization=" + sonarOrganization,
        "-Dsonar.projectKey=" + projectKey,
        "-Dsonar.projectName=" + projectName,
        "-Dsonar.scanner.connectTimeout=60",
        "-Dsonar.scanner.socketTimeout=120",
        "-Dsonar.scanner.responseTimeout=120"
);

        } else {

            processBuilder = new ProcessBuilder(
        scannerCommand,
        "-Dsonar.host.url=https://sonarcloud.io",
        "-Dsonar.organization=" + sonarOrganization,
        "-Dsonar.projectKey=" + projectKey,
        "-Dsonar.projectName=" + projectName,
        "-Dsonar.scanner.connectTimeout=60",
        "-Dsonar.scanner.socketTimeout=120",
        "-Dsonar.scanner.responseTimeout=120"
);
        }

        processBuilder.directory(workspace.toFile());
        processBuilder.redirectErrorStream(true);
        processBuilder.redirectOutput(logFile.toFile());

        processBuilder.environment().put(
                "SONAR_TOKEN",
                sonarToken
        );

        long scanStartTime = System.nanoTime();

        logger.info(
                "SonarScanner started for project: {}",
                projectKey
        );
        try (var paths = java.nio.file.Files.walk(workspace)) {

    long totalFiles = paths
            .filter(java.nio.file.Files::isRegularFile)
            .count();

    logger.info(
            "Repository workspace contains {} files before SonarScanner execution.",
            totalFiles
    );
}

        Process process = processBuilder.start();

        boolean completed = process.waitFor(
                SCAN_TIMEOUT_MINUTES,
                TimeUnit.MINUTES
        );

        long scanDuration = TimeUnit.NANOSECONDS.toSeconds(
                System.nanoTime() - scanStartTime
        );

        if (!completed) {

            process.destroyForcibly();
            process.waitFor();

            logger.error(
                    "SonarScanner timed out for {} after {} seconds",
                    projectKey,
                    scanDuration
            );

            throw new IOException(
                    "SonarScanner timed out after "
                            + SCAN_TIMEOUT_MINUTES + " minutes."
            );
        }

        int exitCode = process.exitValue();

        logger.info(
                "SonarScanner finished for {} in {} seconds. Exit code: {}",
                projectKey,
                scanDuration,
                exitCode
        );
        if (java.nio.file.Files.exists(logFile)) {

    try (var lines = java.nio.file.Files.lines(logFile)) {

        lines.filter(line ->
                line.toLowerCase().contains("cache")
                        || line.toLowerCase().contains("analysis mode")
                        || line.toLowerCase().contains("incremental")
        ).forEach(line ->
                logger.info("[SonarScanner Diagnostic] {}", line)
        );
    }
}

        if (exitCode != 0) {

            String log = "";

            if (java.nio.file.Files.exists(logFile)) {

                try (var reader =
                             java.nio.file.Files.newBufferedReader(logFile)) {

                    StringBuilder output = new StringBuilder();
                    String line;

                    while ((line = reader.readLine()) != null
                            && output.length() < 3000) {

                        int remaining = 3000 - output.length();

                        output.append(
                                line,
                                0,
                                Math.min(line.length(), remaining)
                        ).append("\n");
                    }

                    log = output.toString();
                }
            }

            throw new IOException(
                    "SonarScanner failed. Details: " + log
            );
        }

        Path reportTaskFile = workspace.resolve(
                ".scannerwork/report-task.txt"
        );

        if (!java.nio.file.Files.exists(reportTaskFile)) {
            throw new IOException(
                    "SonarScanner completed without generating report-task.txt."
            );
        }

        return reportTaskFile;
    }

    public String extractTaskId(Path reportTaskFile)
            throws IOException {

        Properties properties = new Properties();

        try (var input = java.nio.file.Files.newInputStream(
                reportTaskFile)) {

            properties.load(input);
        }

        String taskId = properties.getProperty("ceTaskId");

        if (taskId == null || taskId.isBlank()) {
            throw new IOException(
                    "SonarCloud Compute Engine task ID not found."
            );
        }

        return taskId;
}
    // CHECK SONARCLOUD TASK STATUS WITHOUT WAITING
    public SonarTaskStatus checkAnalysisStatus(String taskId)
            throws IOException {

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException(
                    "SonarCloud task ID cannot be empty."
            );
        }

        Map response = sonarQubeRestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/api/ce/task")
                        .queryParam("id", taskId)
                        .build())
                .retrieve()
                .body(Map.class);

        if (response == null) {
            throw new IOException("Empty response from SonarCloud.");
        }

        Map<?, ?> task = (Map<?, ?>) response.get("task");

        if (task == null) {
            throw new IOException(
                    "SonarCloud task information not found."
            );
        }

        String status = (String) task.get("status");

        if ("SUCCESS".equals(status)) {

            String analysisId = (String) task.get("analysisId");

            if (analysisId == null || analysisId.isBlank()) {
                throw new IOException(
                        "SonarCloud completed without an analysis ID."
                );
            }

            return new SonarTaskStatus(status, analysisId);
        }

        if ("FAILED".equals(status) || "CANCELED".equals(status)
                || "PENDING".equals(status)
                || "IN_PROGRESS".equals(status)) {

            return new SonarTaskStatus(status, null);
        }

        throw new IOException(
                "Unexpected SonarCloud task status: " + status
        );
    }



    public String waitForAnalysis(String taskId)
            throws InterruptedException, IOException {

        if (taskId == null || taskId.isBlank()) {
            throw new IllegalArgumentException(
                    "SonarCloud task ID cannot be empty."
            );
        }

        long processingStart = System.nanoTime();
        int pollCount = 0;

        long timeout = System.currentTimeMillis()
                + TimeUnit.MINUTES.toMillis(5);

        while (System.currentTimeMillis() < timeout) {

            pollCount++;

            Map response = sonarQubeRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path("/api/ce/task")
                            .queryParam("id", taskId)
                            .build())
                    .retrieve()
                    .body(Map.class);

            if (response == null) {
                throw new IOException(
                        "Empty response from SonarCloud."
                );
            }

            Map task = (Map) response.get("task");

            if (task == null) {
                throw new IOException(
                        "SonarCloud task information not found."
                );
            }

            String status = (String) task.get("status");

            if ("SUCCESS".equals(status)) {

                String analysisId =
                        (String) task.get("analysisId");

                if (analysisId == null || analysisId.isBlank()) {
                    throw new IOException(
                            "SonarCloud completed without an analysis ID."
                    );
                }

                long processingSeconds =
                        TimeUnit.NANOSECONDS.toSeconds(
                                System.nanoTime() - processingStart
                        );

                logger.info(
                        "SonarCloud processing completed for task {} in {} seconds after {} checks",
                        taskId,
                        processingSeconds,
                        pollCount
                );

                return analysisId;
            }

            if ("FAILED".equals(status)
                    || "CANCELED".equals(status)) {

                long processingSeconds =
                        TimeUnit.NANOSECONDS.toSeconds(
                                System.nanoTime() - processingStart
                        );

                logger.error(
                        "SonarCloud task {} ended with status {} after {} seconds and {} checks",
                        taskId,
                        status,
                        processingSeconds,
                        pollCount
                );

                throw new IOException(
                        "SonarCloud analysis ended with status: "
                                + status
                );
            }

            if (!"PENDING".equals(status)
                    && !"IN_PROGRESS".equals(status)) {

                throw new IOException(
                        "Unexpected SonarCloud task status: "
                                + status
                );
            }

            Thread.sleep(5000);
        }

        long processingSeconds =
                TimeUnit.NANOSECONDS.toSeconds(
                        System.nanoTime() - processingStart
                );

        logger.error(
                "SonarCloud processing timed out for task {} after {} seconds and {} checks",
                taskId,
                processingSeconds,
                pollCount
        );

        throw new IOException(
                "Timed out waiting for SonarCloud analysis."
        );
    }
}
