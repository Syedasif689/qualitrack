
package com.qualitrack.analysis.engine;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;

@Service
public class WorkspaceService {

    private final Path workspaceRoot;

    public WorkspaceService() throws IOException {

        Path tempDirectory = Path.of(
                System.getProperty("java.io.tmpdir")
        ).toAbsolutePath().normalize();

        this.workspaceRoot = tempDirectory.resolve(
                "qualitrack-workspaces"
        );

        Files.createDirectories(workspaceRoot);

        if (Files.isSymbolicLink(workspaceRoot)) {
            throw new IOException(
                    "Workspace root must not be a symbolic link."
            );
        }

        if (Files.getFileStore(workspaceRoot)
                .supportsFileAttributeView("posix")) {

            Files.setPosixFilePermissions(
                    workspaceRoot,
                    PosixFilePermissions.fromString("rwx------")
            );
        }
    }

    public Path createWorkspace(String prefix)
            throws IOException {

        if (prefix == null ||
                !prefix.matches("[a-zA-Z0-9_-]+")) {
            throw new IOException(
                    "Invalid workspace prefix."
            );
        }

        if (!Files.isDirectory(
                workspaceRoot,
                LinkOption.NOFOLLOW_LINKS
        ) || Files.isSymbolicLink(workspaceRoot)) {

            throw new IOException(
                    "Workspace root is not secure."
            );
        }

        if (Files.getFileStore(workspaceRoot)
                .supportsFileAttributeView("posix")) {

            return Files.createTempDirectory(
                    workspaceRoot,
                    prefix,
                    PosixFilePermissions.asFileAttribute(
                            PosixFilePermissions.fromString("rwx------")
                    )
            );
        }

        return Files.createTempDirectory(
                workspaceRoot,
                prefix
        );
    }
}
