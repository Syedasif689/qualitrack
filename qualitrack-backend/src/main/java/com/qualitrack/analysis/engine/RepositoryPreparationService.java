
package com.qualitrack.analysis.engine;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;

@Service
public class RepositoryPreparationService {

    private final RepositoryProcessingService processingService;
    private final LanguageDetectionService languageDetectionService;
    private final GitHubRepositoryService githubRepositoryService;

    public RepositoryPreparationService(
            RepositoryProcessingService processingService,
            LanguageDetectionService languageDetectionService,
            GitHubRepositoryService githubRepositoryService) {

        this.processingService = processingService;
        this.languageDetectionService = languageDetectionService;
        this.githubRepositoryService = githubRepositoryService;
    }

    // Prepare ZIP repository
    public PreparedRepository prepareZip(Path zipFile)
            throws IOException {

        Path workspace = processingService.extractZip(zipFile);

        return prepareWorkspace(workspace);
    }

    // Prepare GitHub repository
    public PreparedRepository prepareGitHub(String repositoryUrl)
            throws IOException {

        Path workspace =
                githubRepositoryService.clonePublicRepository(
                        repositoryUrl
                );

        return prepareWorkspace(workspace);
    }

    // Common preparation workflow
    private PreparedRepository prepareWorkspace(Path workspace)
            throws IOException {

        try {

            Map<String, Integer> languages =
                    languageDetectionService.detectLanguages(workspace);

            if (languages.isEmpty()) {
                throw new IOException(
                        "No supported programming languages detected."
                );
            }

            return new PreparedRepository(
                    workspace,
                    languages
            );

        } catch (Exception exception) {

            processingService.deleteWorkspace(workspace);

            if (exception instanceof IOException ioException) {
                throw ioException;
            }

            throw new IOException(
                    "Repository preparation failed.",
                    exception
            );
        }
    }

    public record PreparedRepository(
            Path workspace,
            Map<String, Integer> languages
    ) {}
}
