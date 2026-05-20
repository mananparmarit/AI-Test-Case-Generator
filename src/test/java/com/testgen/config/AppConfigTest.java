package com.testgen.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class AppConfigTest {

    @Test
    @DisplayName("defaults() returns sensible default values")
    void defaultConfig() {
        AppConfig config = AppConfig.defaults();

        assertEquals("http://localhost:5000", config.getAiServerUrl());
        assertEquals("gpt4", config.getAiModel());
        assertEquals(60, config.getAiTimeoutSeconds());
        assertEquals(5, config.getMaxTestsPerMethod());
        assertTrue(config.isIncludeEdgeCases());
        assertTrue(config.isIncludeNullChecks());
        assertTrue(config.isIncludeBoundaryTests());
        assertEquals("src/test/java", config.getTestOutputDir());
        assertEquals("{ClassName}AITest", config.getNamingPattern());
        assertFalse(config.isOverwriteExisting());
        assertEquals(3, config.getImpactDepth());
        assertTrue(config.isStagedOnly());
    }

    @Test
    @DisplayName("load() reads YAML config file")
    void loadsYamlConfig(@TempDir Path tempDir) throws IOException {
        Path configFile = tempDir.resolve("config.yml");
        Files.writeString(configFile, """
                ai:
                  model: "codebert"
                  server_url: "http://localhost:8080"
                  timeout_seconds: 30
                generation:
                  max_tests_per_method: 3
                  include_edge_cases: false
                impact_analysis:
                  max_depth: 2
                """);

        AppConfig config = AppConfig.load(configFile);

        assertEquals("codebert", config.getAiModel());
        assertEquals("http://localhost:8080", config.getAiServerUrl());
        assertEquals(30, config.getAiTimeoutSeconds());
        assertEquals(3, config.getMaxTestsPerMethod());
        assertFalse(config.isIncludeEdgeCases());
        assertEquals(2, config.getImpactDepth());
    }

    @Test
    @DisplayName("load() returns defaults for missing file")
    void returnsDefaultsForMissingFile() {
        AppConfig config = AppConfig.load(Path.of("nonexistent.yml"));
        assertEquals("gpt4", config.getAiModel());
        assertEquals(5, config.getMaxTestsPerMethod());
    }
}
