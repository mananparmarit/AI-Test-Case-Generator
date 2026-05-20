package com.testgen.generator;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.testgen.config.AppConfig;
import com.testgen.model.GeneratedTest;
import com.testgen.model.ImpactResult;
import com.testgen.model.MethodChange;

import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;

/**
 * Calls the AI service (local CodeBERT or OpenAI GPT-4) to generate
 * JUnit 5 test code for changed and impacted methods.
 */
public class AITestGenerator {

    private final AppConfig config;
    private final HttpClient httpClient;
    private final Gson gson;

    public AITestGenerator(AppConfig config) {
        this.config = config;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build();
        this.gson = new Gson();
    }

    /**
     * Generates JUnit tests for a changed method and its impacted classes.
     */
    public List<GeneratedTest> generateTests(MethodChange change, ImpactResult impact) {
        List<GeneratedTest> tests = new ArrayList<>();

        // Generate test for the changed method itself
        String prompt = buildPrompt(change, impact);
        String testCode = callAIService(prompt);

        if (testCode != null && !testCode.isBlank()) {
            String testClassName = config.getNamingPattern()
                    .replace("{ClassName}", change.getClassName());
            String packageName = extractPackage(change.getFilePath());

            tests.add(new GeneratedTest(
                    testClassName, packageName, testCode,
                    change.getMethodName(), true));
        }

        return tests;
    }

    /**
     * Builds a structured prompt for the AI model with full context
     * about the changed method and its dependencies.
     */
    String buildPrompt(MethodChange change, ImpactResult impact) {
        StringBuilder prompt = new StringBuilder();
        prompt.append("Generate comprehensive JUnit 5 tests for this Java method.\n\n");

        prompt.append("CLASS: ").append(change.getClassName()).append("\n");
        prompt.append("METHOD: ").append(change.getMethodSignature()).append("\n");
        prompt.append("CHANGE TYPE: ").append(change.getChangeType()).append("\n\n");

        prompt.append("METHOD CODE:\n");
        prompt.append(change.getNewCode()).append("\n\n");

        if (impact != null && !impact.getAllImpactedClasses().isEmpty()) {
            prompt.append("IMPACTED CLASSES (also need testing):\n");
            for (String cls : impact.getAllImpactedClasses()) {
                prompt.append("  - ").append(cls).append("\n");
            }
            prompt.append("\n");
        }

        prompt.append("REQUIREMENTS:\n");
        prompt.append("- Use JUnit 5 (@Test, @DisplayName)\n");
        prompt.append("- Use assertEquals, assertThrows, assertNotNull\n");
        prompt.append("- Include a test for the normal/happy path\n");

        if (config.isIncludeEdgeCases()) {
            prompt.append("- Include edge case tests\n");
        }
        if (config.isIncludeNullChecks()) {
            prompt.append("- Include null input tests\n");
        }
        if (config.isIncludeBoundaryTests()) {
            prompt.append("- Include boundary value tests (0, -1, MAX_VALUE)\n");
        }

        prompt.append("- Use descriptive @DisplayName annotations\n");
        prompt.append("- Maximum ").append(config.getMaxTestsPerMethod()).append(" test methods\n");
        prompt.append("\nGenerate ONLY the Java test class code. No explanations.\n");

        return prompt.toString();
    }

    /**
     * Calls the AI service via HTTP POST and returns generated test code.
     * Falls back to a template-based approach if the service is unavailable.
     */
    private String callAIService(String prompt) {
        try {
            JsonObject requestBody = new JsonObject();
            requestBody.addProperty("prompt", prompt);
            requestBody.addProperty("model", config.getAiModel());
            requestBody.addProperty("max_tests", config.getMaxTestsPerMethod());

            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(config.getAiServerUrl() + "/generate"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(config.getAiTimeoutSeconds()))
                    .POST(HttpRequest.BodyPublishers.ofString(gson.toJson(requestBody)))
                    .build();

            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());

            if (response.statusCode() == 200) {
                JsonObject result = gson.fromJson(response.body(), JsonObject.class);
                if (result.has("test_code")) {
                    return result.get("test_code").getAsString();
                }
            }

            System.err.println("AI service returned status " + response.statusCode());
        } catch (ConnectException e) {
            System.err.println("AI service not available at " + config.getAiServerUrl()
                    + ". Using template-based generation.");
        } catch (Exception e) {
            System.err.println("Error calling AI service: " + e.getMessage());
        }

        return generateFallbackTest(prompt);
    }

    /**
     * Template-based fallback when the AI service is unavailable.
     * Generates a basic but compilable test skeleton.
     */
    private String generateFallbackTest(String prompt) {
        // Extract class and method info from prompt
        String className = extractFromPrompt(prompt, "CLASS: ");
        String methodSig = extractFromPrompt(prompt, "METHOD: ");
        String methodName = methodSig.contains("(") ? methodSig.substring(0, methodSig.indexOf("(")) : methodSig;

        String capitalizedMethod = methodName.substring(0, 1).toUpperCase() + methodName.substring(1);

        return String.format("""
                import org.junit.jupiter.api.Test;
                import org.junit.jupiter.api.DisplayName;
                import static org.junit.jupiter.api.Assertions.*;
                
                /**
                 * AI-Generated Tests for %s.%s
                 * Generated by AI Test Generator
                 */
                class %sAITest {
                
                    @Test
                    @DisplayName("%s - normal case")
                    void test%sNormalCase() {
                        %s instance = new %s();
                        // TODO: Add proper test setup and assertions
                        assertNotNull(instance);
                    }
                
                    @Test
                    @DisplayName("%s - edge case with null input")
                    void test%sNullInput() {
                        %s instance = new %s();
                        // TODO: Test null handling
                        assertNotNull(instance);
                    }
                
                    @Test
                    @DisplayName("%s - boundary values")
                    void test%sBoundaryValues() {
                        %s instance = new %s();
                        // TODO: Test boundary conditions
                        assertNotNull(instance);
                    }
                }
                """,
                className, methodName,
                className,
                methodName, capitalizedMethod, className, className,
                methodName, capitalizedMethod, className, className,
                methodName, capitalizedMethod, className, className);
    }

    private String extractFromPrompt(String prompt, String key) {
        int idx = prompt.indexOf(key);
        if (idx < 0) return "Unknown";
        int start = idx + key.length();
        int end = prompt.indexOf("\n", start);
        return end > start ? prompt.substring(start, end).trim() : "Unknown";
    }

    private String extractPackage(String filePath) {
        if (filePath == null) return "";
        String normalized = filePath.replace('\\', '/');
        int srcIdx = normalized.indexOf("src/main/java/");
        if (srcIdx < 0) return "";
        String relative = normalized.substring(srcIdx + "src/main/java/".length());
        int lastSlash = relative.lastIndexOf('/');
        if (lastSlash < 0) return "";
        return relative.substring(0, lastSlash).replace('/', '.');
    }
}
