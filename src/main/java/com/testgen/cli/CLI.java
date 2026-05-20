package com.testgen.cli;

import com.testgen.analyzer.ChangeDetector;
import com.testgen.analyzer.ImpactAnalyzer;
import com.testgen.config.AppConfig;
import com.testgen.generator.AITestGenerator;
import com.testgen.generator.TestFileWriter;
import com.testgen.git.GitIntegration;
import com.testgen.model.GeneratedTest;
import com.testgen.model.ImpactResult;
import com.testgen.model.MethodChange;

import java.nio.file.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Command-line entry point for the AI Test Generator.
 *
 * Usage:
 *   java -jar ai-test-generator.jar --project /path/to/project
 *   java -jar ai-test-generator.jar --project . --config testgen.yml
 *   java -jar ai-test-generator.jar --files src/main/java/Service.java
 */
public class CLI {

    public static void main(String[] args) {
        long startTime = System.currentTimeMillis();
        System.out.println("\n=== AI Test Generator v1.0.0 ===\n");

        try {
            CliArgs cliArgs = parseArgs(args);
            run(cliArgs);
        } catch (Exception e) {
            System.err.println("Error: " + e.getMessage());
            e.printStackTrace();
            System.exit(1);
        }

        long elapsed = System.currentTimeMillis() - startTime;
        System.out.printf("\nCompleted in %.1f seconds\n", elapsed / 1000.0);
    }

    private static void run(CliArgs cliArgs) throws Exception {
        Path projectRoot = cliArgs.projectRoot;
        AppConfig config = cliArgs.configPath != null
                ? AppConfig.load(cliArgs.configPath)
                : AppConfig.defaults();

        // PHASE 1: Detect changed files
        System.out.println("[Phase 1] Detecting changes...");

        List<String> changedFiles;
        if (cliArgs.specificFiles != null && !cliArgs.specificFiles.isEmpty()) {
            changedFiles = cliArgs.specificFiles;
            System.out.println("  Using specified files: " + changedFiles);
        } else {
            GitIntegration gitIntegration = new GitIntegration(projectRoot);
            changedFiles = config.isStagedOnly()
                    ? gitIntegration.getStagedJavaFiles()
                    : gitIntegration.getChangedJavaFiles();
            gitIntegration.close();
        }

        if (changedFiles.isEmpty()) {
            System.out.println("  No Java file changes detected. Nothing to do.");
            return;
        }

        System.out.println("  Found " + changedFiles.size() + " changed Java file(s):");
        changedFiles.forEach(f -> System.out.println("    -> " + f));

        // PHASE 2: AST-based change detection
        System.out.println("\n[Phase 2] Analyzing AST changes...");

        ChangeDetector changeDetector = new ChangeDetector();
        List<MethodChange> allChanges = new ArrayList<>();

        GitIntegration gitIntegration = new GitIntegration(projectRoot);

        for (String file : changedFiles) {
            String oldContent = gitIntegration.getFileContentAtHead(file);
            String newContent = Files.readString(projectRoot.resolve(file));
            List<MethodChange> changes = changeDetector.detectChanges(oldContent, newContent, file);
            allChanges.addAll(changes);
        }

        if (allChanges.isEmpty()) {
            System.out.println("  No method-level changes detected (only cosmetic changes).");
            return;
        }

        System.out.println("  Found " + allChanges.size() + " method change(s):");
        allChanges.forEach(c -> System.out.println("    -> " + c));

        // PHASE 3: Impact analysis
        System.out.println("\n[Phase 3] Analyzing impact...");

        ImpactAnalyzer impactAnalyzer = new ImpactAnalyzer(config.getImpactDepth(), config.getIgnorePackages());
        impactAnalyzer.buildDependencyGraph(projectRoot);

        System.out.println("  Dependency graph: " + impactAnalyzer.getTotalClasses() + " classes indexed");

        List<ImpactResult> impactResults = new ArrayList<>();
        for (MethodChange change : allChanges) {
            ImpactResult impact = impactAnalyzer.analyzeImpact(change);
            impactResults.add(impact);
            if (impact.getTotalImpactedClasses() > 0) {
                System.out.println("  " + change.getClassName() + "." + change.getMethodName()
                        + " impacts " + impact.getTotalImpactedClasses() + " class(es)");
            }
        }

        // PHASE 4: AI Test Generation
        System.out.println("\n[Phase 4] Generating tests with AI...");

        AITestGenerator aiGenerator = new AITestGenerator(config);
        List<GeneratedTest> rawTests = new ArrayList<>();

        for (int i = 0; i < allChanges.size(); i++) {
            MethodChange change = allChanges.get(i);
            ImpactResult impact = impactResults.get(i);

            System.out.println("  Generating for " + change.getClassName() + "." + change.getMethodName() + "...");
            List<GeneratedTest> tests = aiGenerator.generateTests(change, impact);
            rawTests.addAll(tests);
        }

        if (rawTests.isEmpty()) {
            System.out.println("  No tests were generated.");
            return;
        }

        // Consolidate tests per class (merge multiple methods into one test file)
        Map<String, GeneratedTest> consolidated = new LinkedHashMap<>();
        for (GeneratedTest test : rawTests) {
            String key = test.getFullClassName();
            if (consolidated.containsKey(key)) {
                GeneratedTest existing = consolidated.get(key);
                String mergedCode = mergeTestCode(existing.getTestCode(), test.getTestCode());
                consolidated.put(key, new GeneratedTest(
                        test.getClassName(), test.getPackageName(), mergedCode,
                        existing.getTargetMethod() + ", " + test.getTargetMethod(),
                        test.isCompilable()));
            } else {
                consolidated.put(key, test);
            }
        }

        List<GeneratedTest> allTests = new ArrayList<>(consolidated.values());
        System.out.println("  Generated " + allTests.size() + " test class(es) from "
                + rawTests.size() + " method(s)");

        // PHASE 5: Write test files
        System.out.println("\n[Phase 5] Writing test files...");

        TestFileWriter writer = new TestFileWriter(config, projectRoot);
        List<Path> writtenFiles = writer.writeTests(allTests);

        // PHASE 6: Stage files (if in git context)
        if (!writtenFiles.isEmpty() && cliArgs.autoStage) {
            System.out.println("\n[Phase 6] Staging generated tests...");
            gitIntegration.stageFiles(writtenFiles, projectRoot);
            System.out.println("  Staged " + writtenFiles.size() + " file(s)");
        }

        gitIntegration.close();

        // Summary
        System.out.println("\n=== SUMMARY ===");
        System.out.println("  Changed methods detected:  " + allChanges.size());
        System.out.println("  Impacted classes found:    "
                + impactResults.stream().mapToInt(ImpactResult::getTotalImpactedClasses).sum());
        System.out.println("  Test files generated:      " + writtenFiles.size());
    }

    private static CliArgs parseArgs(String[] args) {
        CliArgs cliArgs = new CliArgs();

        for (int i = 0; i < args.length; i++) {
            switch (args[i]) {
                case "--project", "-p" -> {
                    i++;
                    cliArgs.projectRoot = Path.of(args[i]).toAbsolutePath();
                }
                case "--config", "-c" -> {
                    i++;
                    cliArgs.configPath = Path.of(args[i]).toAbsolutePath();
                }
                case "--files", "-f" -> {
                    i++;
                    cliArgs.specificFiles = Arrays.asList(args[i].split(","));
                }
                case "--no-stage" -> cliArgs.autoStage = false;
                case "--help", "-h" -> {
                    printHelp();
                    System.exit(0);
                }
                default -> {
                    if (!args[i].startsWith("-")) {
                        cliArgs.projectRoot = Path.of(args[i]).toAbsolutePath();
                    }
                }
            }
        }

        if (cliArgs.projectRoot == null) {
            cliArgs.projectRoot = Path.of(".").toAbsolutePath().normalize();
        }

        return cliArgs;
    }

    private static void printHelp() {
        System.out.println("""
                Usage: java -jar ai-test-generator.jar [OPTIONS]
                
                Options:
                  --project, -p <path>    Path to the Java project root (default: current dir)
                  --config,  -c <file>    Path to testgen-config.yml
                  --files,   -f <files>   Comma-separated list of specific files to analyze
                  --no-stage              Don't auto-stage generated tests in git
                  --help,    -h           Show this help message
                
                Examples:
                  java -jar ai-test-generator.jar --project /my/java/project
                  java -jar ai-test-generator.jar -p . -c config/testgen.yml
                  java -jar ai-test-generator.jar -f src/main/java/Service.java
                """);
    }

    /**
     * Merges two generated test class bodies into one by extracting
     * @Test methods from the second and appending them to the first.
     */
    private static String mergeTestCode(String existing, String incoming) {
        // Extract test methods from incoming code (everything between class braces)
        Pattern methodPattern = Pattern.compile("(\\s+@Test\\b[\\s\\S]*?\\n    \\}\\n)");
        Matcher matcher = methodPattern.matcher(incoming);
        StringBuilder newMethods = new StringBuilder();
        while (matcher.find()) {
            newMethods.append(matcher.group(1));
        }

        if (newMethods.length() == 0) return existing;

        // Insert before the last closing brace of existing class
        int lastBrace = existing.lastIndexOf('}');
        if (lastBrace < 0) return existing;
        return existing.substring(0, lastBrace) + newMethods + "}\n";
    }

    private static class CliArgs {
        Path projectRoot;
        Path configPath;
        List<String> specificFiles;
        boolean autoStage = true;
    }
}
