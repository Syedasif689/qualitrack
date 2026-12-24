
package com.qualitrack.analysis.engine;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

@Service
public class LanguageDetectionService {

    private static final Map<String, String> EXTENSIONS =
            Map.ofEntries(
                    Map.entry(".java", "Java"),
                    Map.entry(".js", "JavaScript"),
                    Map.entry(".jsx", "JavaScript"),
                    Map.entry(".ts", "TypeScript"),
                    Map.entry(".tsx", "TypeScript"),
                    Map.entry(".py", "Python"),
                    Map.entry(".c", "C"),
                    Map.entry(".h", "C/C++"),
                    Map.entry(".cpp", "C++"),
                    Map.entry(".cc", "C++"),
                    Map.entry(".hpp", "C++"),
                    Map.entry(".cs", "C#"),
                    Map.entry(".php", "PHP"),
                    Map.entry(".go", "Go"),
                    Map.entry(".rb", "Ruby"),
                    Map.entry(".rs", "Rust"),
                    Map.entry(".kt", "Kotlin"),
                    Map.entry(".swift", "Swift"),
                    Map.entry(".html", "HTML"),
                    Map.entry(".css", "CSS"),
                    Map.entry(".sql", "SQL")
            );

    private static final Set<String> IGNORED_DIRECTORIES =
            Set.of(
                    ".git",
                    "node_modules",
                    "target",
                    "build",
                    "dist",
                    ".idea",
                    ".vscode",
                    "__pycache__",
                    "vendor"
            );

    public Map<String, Integer> detectLanguages(Path projectPath)
            throws IOException {

        Map<String, Integer> languageCounts = new HashMap<>();

        try (Stream<Path> paths = Files.walk(projectPath)) {

            paths.filter(Files::isRegularFile)
                    .filter(path -> !isInsideIgnoredDirectory(
                            projectPath, path))
                    .forEach(path -> {

                        String fileName = path.getFileName()
                                .toString()
                                .toLowerCase();

                        String language = EXTENSIONS.entrySet()
                                .stream()
                                .filter(entry -> fileName.endsWith(
                                        entry.getKey()))
                                .map(Map.Entry::getValue)
                                .findFirst()
                                .orElse(null);

                        if (language != null) {
                            languageCounts.merge(
                                    language, 1, Integer::sum
                            );
                        }
                    });
        }

        return languageCounts;
    }

    private boolean isInsideIgnoredDirectory(
            Path root, Path file) {

        Path relativePath = root.relativize(file);

        for (Path part : relativePath) {
            if (IGNORED_DIRECTORIES.contains(
                    part.toString())) {
                return true;
            }
        }

        return false;
    }
}
