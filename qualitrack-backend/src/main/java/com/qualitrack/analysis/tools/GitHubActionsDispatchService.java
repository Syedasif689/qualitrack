
package com.qualitrack.analysis.tools;

import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class GitHubActionsDispatchService {

    private final RestClient restClient;

    @Value("${app.github.token:}")
    private String githubToken;

    @Value("${app.github.callback-secret:}")
private String callbackSecret;

    @Value("${app.github.repository}")
    private String repository;

    @Value("${app.github.workflow-file}")
    private String workflowFile;

    public GitHubActionsDispatchService(RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl("https://api.github.com")
                .build();
    }

    public void dispatchAnalysis(
            Long analysisId,
            String repositoryUrl,
            String projectKey,
            String projectName) {

        if (githubToken == null || githubToken.isBlank()) {
            throw new IllegalStateException(
                    "GitHub Actions token is not configured."
            );
        }

        String[] parts = repository.split("/");

        if (parts.length != 2
                || parts[0].isBlank()
                || parts[1].isBlank()) {
            throw new IllegalStateException(
                    "Invalid GitHub repository configuration."
            );
        }

        Map<String, Object> requestBody = Map.of(
                "ref", "main",
                "inputs", Map.of(
                        "analysis_id", analysisId.toString(),
                        "repository_url", repositoryUrl,
                        "project_key", projectKey,
                        "project_name", projectName
                )
        );

        restClient.post()
                .uri(
                        "/repos/{owner}/{repo}/actions/workflows/{workflow}/dispatches",
                        parts[0],
                        parts[1],
                        workflowFile
                )
                .header(
                        HttpHeaders.AUTHORIZATION,
                        "Bearer " + githubToken
                )
                .header(
                        "X-GitHub-Api-Version",
                        "2022-11-28"
                )
                .contentType(MediaType.APPLICATION_JSON)
                .body(requestBody)
                .retrieve()
                .toBodilessEntity();
    }
}
