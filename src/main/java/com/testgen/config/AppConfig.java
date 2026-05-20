package com.testgen.config;

import org.yaml.snakeyaml.Yaml;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Loads and provides access to application configuration.
 */
public class AppConfig {

    private String aiServerUrl = "http://localhost:5000";
    private String aiModel = "gpt4";
    private int aiTimeoutSeconds = 60;
    private int maxTestsPerMethod = 5;
    private boolean includeEdgeCases = true;
    private boolean includeNullChecks = true;
    private boolean includeBoundaryTests = true;
    private String testOutputDir = "src/test/java";
    private String namingPattern = "{ClassName}AITest";
    private boolean overwriteExisting = false;
    private int impactDepth = 3;
    private List<String> ignorePackages = new ArrayList<>();
    private boolean stagedOnly = true;

    public static AppConfig load(Path configPath) {
        AppConfig config = new AppConfig();
        if (configPath != null && Files.exists(configPath)) {
            try (InputStream is = Files.newInputStream(configPath)) {
                Yaml yaml = new Yaml();
                Map<String, Object> root = yaml.load(is);
                if (root != null) {
                    config.parseConfig(root);
                }
            } catch (IOException e) {
                System.err.println("Warning: Could not load config file, using defaults: " + e.getMessage());
            }
        }
        return config;
    }

    public static AppConfig defaults() {
        return new AppConfig();
    }

    @SuppressWarnings("unchecked")
    private void parseConfig(Map<String, Object> root) {
        Map<String, Object> ai = (Map<String, Object>) root.getOrDefault("ai", Map.of());
        aiServerUrl = (String) ai.getOrDefault("server_url", aiServerUrl);
        aiModel = (String) ai.getOrDefault("model", aiModel);
        aiTimeoutSeconds = (int) ai.getOrDefault("timeout_seconds", aiTimeoutSeconds);

        Map<String, Object> gen = (Map<String, Object>) root.getOrDefault("generation", Map.of());
        maxTestsPerMethod = (int) gen.getOrDefault("max_tests_per_method", maxTestsPerMethod);
        includeEdgeCases = (boolean) gen.getOrDefault("include_edge_cases", includeEdgeCases);
        includeNullChecks = (boolean) gen.getOrDefault("include_null_checks", includeNullChecks);
        includeBoundaryTests = (boolean) gen.getOrDefault("include_boundary_tests", includeBoundaryTests);

        Map<String, Object> output = (Map<String, Object>) root.getOrDefault("output", Map.of());
        testOutputDir = (String) output.getOrDefault("test_directory", testOutputDir);
        namingPattern = (String) output.getOrDefault("naming_convention", namingPattern);
        overwriteExisting = (boolean) output.getOrDefault("overwrite_existing", overwriteExisting);

        Map<String, Object> impact = (Map<String, Object>) root.getOrDefault("impact_analysis", Map.of());
        impactDepth = (int) impact.getOrDefault("max_depth", impactDepth);
        ignorePackages = (List<String>) impact.getOrDefault("ignore_packages", ignorePackages);

        Map<String, Object> git = (Map<String, Object>) root.getOrDefault("git", Map.of());
        stagedOnly = (boolean) git.getOrDefault("staged_only", stagedOnly);
    }

    public String getAiServerUrl() { return aiServerUrl; }
    public String getAiModel() { return aiModel; }
    public int getAiTimeoutSeconds() { return aiTimeoutSeconds; }
    public int getMaxTestsPerMethod() { return maxTestsPerMethod; }
    public boolean isIncludeEdgeCases() { return includeEdgeCases; }
    public boolean isIncludeNullChecks() { return includeNullChecks; }
    public boolean isIncludeBoundaryTests() { return includeBoundaryTests; }
    public String getTestOutputDir() { return testOutputDir; }
    public String getNamingPattern() { return namingPattern; }
    public boolean isOverwriteExisting() { return overwriteExisting; }
    public int getImpactDepth() { return impactDepth; }
    public List<String> getIgnorePackages() { return ignorePackages; }
    public boolean isStagedOnly() { return stagedOnly; }
}
