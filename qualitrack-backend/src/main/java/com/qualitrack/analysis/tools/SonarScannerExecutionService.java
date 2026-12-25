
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
