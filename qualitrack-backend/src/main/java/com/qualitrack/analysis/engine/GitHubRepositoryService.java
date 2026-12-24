
package com.qualitrack.analysis.engine;

import org.eclipse.jgit.api.Git;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.regex.Pattern;

@Service
public class GitHubRepositoryService {

    private static final Pattern REPOSITORY_PATH =
            Pattern.compile(
                    "^/[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+(?:\\.git)?/?$"
            );

    private final WorkspaceService workspaceService;

    public GitHubRepositoryService(
            WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    public Path clonePublicRepository(String repositoryUrl)
            throws IOException {

        if (repositoryUrl == null || repositoryUrl.isBlank()) {
            throw new IOException(
                    "GitHub repository URL is required."
            );
        }

        URI uri;

        try {
            uri = URI.create(repositoryUrl.trim());
        } catch (IllegalArgumentException exception) {
            throw new IOException(
                    "Invalid GitHub repository URL.",
                    exception
            );
        }

        if (!"https".equalsIgnoreCase(uri.getScheme())
                || !"github.com".equalsIgnoreCase(uri.getHost())
                || uri.getUserInfo() != null
                || uri.getPort() != -1
                || uri.getQuery() != null
                || uri.getFragment() != null
                || !REPOSITORY_PATH.matcher(
                        uri.getPath()).matches()) {

            throw new IOException(
                    "Invalid public GitHub repository URL."
            );
        }

        // Create workspace before entering the cloning try block.
        // Therefore, workspace is guaranteed to be non-null below.
        Path workspace = workspaceService.createWorkspace(
                "qualitrack-github-"
        );

        try (Git git = Git.cloneRepository()
        .setURI(uri.toString())
        .setDirectory(workspace.toFile())
        .setCloneAllBranches(false)
        .setTimeout(60)
        .call()) {

            return workspace;

        } catch (Exception exception) {

            try {
                deleteWorkspace(workspace);
            } catch (IOException cleanupException) {
                exception.addSuppressed(cleanupException);
            }

            if (exception instanceof IOException ioException) {
                throw ioException;
            }

            throw new IOException(
                    "Unable to retrieve GitHub repository: "
                            + exception.getMessage(),
                    exception
            );
        }
    }

    private void deleteWorkspace(Path workspace)
            throws IOException {

        if (!Files.exists(workspace)) {
            return;
        }

        try (var paths = Files.walk(workspace)) {

            for (Path path : paths
                    .sorted(Comparator.reverseOrder())
                    .toList()) {

                Files.deleteIfExists(path);
            }
        }
    }
}
