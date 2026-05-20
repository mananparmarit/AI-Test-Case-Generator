package com.testgen.generator;

import com.testgen.config.AppConfig;
import com.testgen.model.GeneratedTest;

import java.io.IOException;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;

/**
 * Writes generated JUnit test files to the project's test directory.
 * Handles directory creation, file naming, and overwrite policies.
 */
public class TestFileWriter {

    private final AppConfig config;
    private final Path projectRoot;

    public TestFileWriter(AppConfig config, Path projectRoot) {
        this.config = config;
        this.projectRoot = projectRoot;
    }

    /**
     * Writes all generated tests to disk and returns the list
     * of file paths that were written.
     */
    public List<Path> writeTests(List<GeneratedTest> tests) throws IOException {
        List<Path> writtenFiles = new ArrayList<>();
        Path testDir = projectRoot.resolve(config.getTestOutputDir());

        for (GeneratedTest test : tests) {
            Path filePath = testDir.resolve(test.getRelativeFilePath());

            if (Files.exists(filePath) && !config.isOverwriteExisting()) {
                System.out.println("  Skipped (exists): " + filePath);
                continue;
            }

            Files.createDirectories(filePath.getParent());

            String fullCode = buildFullTestCode(test);
            Files.writeString(filePath, fullCode, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING);

            writtenFiles.add(filePath);
            System.out.println("  Written: " + filePath);
        }

        return writtenFiles;
    }

    /**
     * Wraps the generated test code with proper package declaration and imports
     * if they are missing.
     */
    private String buildFullTestCode(GeneratedTest test) {
        String code = test.getTestCode();

        if (!code.contains("package ") && !test.getPackageName().isEmpty()) {
            code = "package " + test.getPackageName() + ";\n\n" + code;
        }

        if (!code.contains("import org.junit.jupiter")) {
            StringBuilder imports = new StringBuilder();
            if (code.contains("package ")) {
                int endOfPackage = code.indexOf(";") + 1;
                String before = code.substring(0, endOfPackage);
                String after = code.substring(endOfPackage);
                imports.append(before).append("\n\n");
                imports.append("import org.junit.jupiter.api.Test;\n");
                imports.append("import org.junit.jupiter.api.DisplayName;\n");
                imports.append("import static org.junit.jupiter.api.Assertions.*;\n\n");
                imports.append(after.trim());
                code = imports.toString();
            }
        }

        return code;
    }
}
