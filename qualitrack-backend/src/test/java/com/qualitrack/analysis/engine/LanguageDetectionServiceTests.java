
package com.qualitrack.analysis.engine;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class LanguageDetectionServiceTests {

    private final LanguageDetectionService service =
            new LanguageDetectionService();

    @TempDir
    Path tempDir;

    private void createFile(String fileName) throws IOException {
        Path file = tempDir.resolve(fileName);

        Files.createDirectories(file.getParent());
        Files.createFile(file);
    }

    @Test
    void shouldDetectSupportedLanguages() throws IOException {

        createFile("Main.java");
        createFile("app.js");
        createFile("app.ts");
        createFile("script.py");
        createFile("index.html");
        createFile("style.css");
        createFile("query.sql");
        createFile("main.cpp");
        createFile("Program.cs");
        createFile("server.go");

        Map<String, Integer> result =
                service.detectLanguages(tempDir);

        assertEquals(1, result.get("Java"));
        assertEquals(1, result.get("JavaScript"));
        assertEquals(1, result.get("TypeScript"));
        assertEquals(1, result.get("Python"));
        assertEquals(1, result.get("HTML"));
        assertEquals(1, result.get("CSS"));
        assertEquals(1, result.get("SQL"));
        assertEquals(1, result.get("C++"));
        assertEquals(1, result.get("C#"));
        assertEquals(1, result.get("Go"));
    }

    @Test
    void shouldCountMultipleFilesOfSameLanguage()
            throws IOException {

        createFile("First.java");
        createFile("Second.java");
        createFile("Third.java");

        Map<String, Integer> result =
                service.detectLanguages(tempDir);

        assertEquals(3, result.get("Java"));
    }

    @Test
    void shouldDetectUppercaseExtensions()
            throws IOException {

        createFile("Main.JAVA");
        createFile("App.JS");

        Map<String, Integer> result =
                service.detectLanguages(tempDir);

        assertEquals(1, result.get("Java"));
        assertEquals(1, result.get("JavaScript"));
    }

    @Test
    void shouldIgnoreConfiguredDirectories()
            throws IOException {

        createFile("Main.java");
        createFile("target/Generated.java");
        createFile("build/Build.java");
        createFile("node_modules/package.js");
        createFile(".git/config.java");
        createFile("vendor/library.php");

        Map<String, Integer> result =
                service.detectLanguages(tempDir);

        assertEquals(1, result.get("Java"));
        assertFalse(result.containsKey("JavaScript"));
        assertFalse(result.containsKey("PHP"));
    }

    @Test
    void shouldIgnoreUnsupportedExtensions()
            throws IOException {

        createFile("README.md");
        createFile("image.png");
        createFile("document.txt");

        Map<String, Integer> result =
                service.detectLanguages(tempDir);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnEmptyMapForEmptyProject()
            throws IOException {

        Map<String, Integer> result =
                service.detectLanguages(tempDir);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldThrowExceptionForInvalidPath() {

        Path invalidPath =
                tempDir.resolve("does-not-exist");

        assertThrows(
                IOException.class,
                () -> service.detectLanguages(invalidPath)
        );
    }
}
