
package com.qualitrack.analysis.engine;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.Comparator;

import org.apache.commons.compress.archivers.zip.ZipArchiveEntry;
import org.apache.commons.compress.archivers.zip.ZipFile;
import org.springframework.stereotype.Service;
import java.nio.file.AccessDeniedException;
import java.nio.file.attribute.DosFileAttributeView;

@Service
public class RepositoryProcessingService {

    private static final long MAX_EXTRACTED_SIZE =
            2L * 1024 * 1024 * 1024;

    private static final int MAX_ENTRIES = 100_000;

    private final WorkspaceService workspaceService;

    public RepositoryProcessingService(
            WorkspaceService workspaceService) {
        this.workspaceService = workspaceService;
    }

    public Path extractZip(Path zipFile) throws IOException {

        Path workspace = workspaceService.createWorkspace(
                "qualitrack-zip-"
        );

        long totalExtractedSize = 0;
        int entryCount = 0;

        Set<Path> extractedPaths = new HashSet<>();

        try (ZipFile archive = ZipFile.builder()
                .setFile(zipFile.toFile())
                .get()) {

            Enumeration<ZipArchiveEntry> entries =
                    archive.getEntries();

            while (entries.hasMoreElements()) {

                ZipArchiveEntry entry = entries.nextElement();

                entryCount++;

                if (entryCount > MAX_ENTRIES) {
                    throw new IOException(
                            "ZIP contains too many entries."
                    );
                }

                Path destination = workspace.resolve(
                        entry.getName()
                ).normalize();

                if (!destination.startsWith(workspace)
                        || destination.equals(workspace)) {
                    throw new IOException(
                            "Invalid ZIP entry detected."
                    );
                }

                if (entry.isUnixSymlink()) {
                    throw new IOException(
                            "Symbolic links are not allowed."
                    );
                }

                if (!extractedPaths.add(destination)) {
                    throw new IOException(
                            "Duplicate ZIP entry detected."
                    );
                }

                if (entry.isDirectory()) {
                    Files.createDirectories(destination);
                    continue;
                }

                long entrySize = entry.getSize();

                if (entrySize < 0 ||
                        entrySize > MAX_EXTRACTED_SIZE -
                                totalExtractedSize) {
                    throw new IOException(
                            "Extracted ZIP size exceeds the allowed limit."
                    );
                }

                Files.createDirectories(
                        destination.getParent()
                );

                try (InputStream input =
                             archive.getInputStream(entry)) {

                    try (var output =
                                 Files.newOutputStream(destination)) {

                        byte[] buffer = new byte[8192];
                        long copied = 0;

                        int bytesRead;

                        while ((bytesRead = input.read(buffer)) != -1) {

                            if (bytesRead >
                                    MAX_EXTRACTED_SIZE -
                                            totalExtractedSize -
                                            copied) {

                                throw new IOException(
                                        "Extracted ZIP size exceeds the allowed limit."
                                );
                            }

                            output.write(buffer, 0, bytesRead);
                            copied += bytesRead;
                        }

                        if (copied != entrySize) {
                            throw new IOException(
                                    "ZIP entry size does not match extracted data."
                            );
                        }

                        totalExtractedSize += copied;
                    }
                }
            }

        } catch (Exception exception) {

            deleteWorkspace(workspace);

            if (exception instanceof IOException ioException) {
                throw ioException;
            }

            throw new IOException(
                    "Unable to extract ZIP file.",
                    exception
            );
        }

        return workspace;
    }

    public void deleteWorkspace(Path workspace) throws IOException {

    if (workspace == null || !Files.exists(workspace)) {
        return;
    }

    try (var paths = Files.walk(workspace)) {

        for (Path path : paths
                .sorted(Comparator.reverseOrder())
                .toList()) {

            IOException lastException = null;

            for (int attempt = 1; attempt <= 5; attempt++) {

                try {

                    // Clear Windows read-only attribute.
                    DosFileAttributeView dosView =
                            Files.getFileAttributeView(
                                    path,
                                    DosFileAttributeView.class
                            );

                    if (dosView != null) {
                        dosView.setReadOnly(false);
                    }

                    path.toFile().setWritable(true);

                    Files.deleteIfExists(path);

                    lastException = null;
                    break;

                } catch (AccessDeniedException exception) {

                    lastException = exception;

                    try {
                        Thread.sleep(500);
                    } catch (InterruptedException interrupted) {

                        Thread.currentThread().interrupt();

                        throw new IOException(
                                "Workspace cleanup interrupted.",
                                interrupted
                        );
                    }
                }
            }

            if (lastException != null) {
                throw new IOException(
                        "Unable to delete workspace path after 5 attempts: "
                                + path,
                        lastException
                );
            }
        }
    }
}
}
