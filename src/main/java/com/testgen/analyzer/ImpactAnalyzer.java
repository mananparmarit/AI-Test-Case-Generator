package com.testgen.analyzer;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.testgen.model.ImpactResult;
import com.testgen.model.MethodChange;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Stream;

/**
 * Performs change impact analysis by building a dependency graph
 * of the Java project and traversing it via BFS from changed methods
 * to discover all directly and indirectly affected classes.
 */
public class ImpactAnalyzer {

    // adjacency list: className -> set of classes that DEPEND ON it (reverse graph)
    private final Map<String, Set<String>> dependencyGraph = new HashMap<>();
    // className -> set of classes it CALLS/USES
    private final Map<String, Set<String>> usageGraph = new HashMap<>();
    private final JavaParser parser = new JavaParser();
    private final int maxDepth;
    private final List<String> ignorePackages;

    public ImpactAnalyzer(int maxDepth, List<String> ignorePackages) {
        this.maxDepth = maxDepth;
        this.ignorePackages = ignorePackages != null ? ignorePackages : List.of();
    }

    /**
     * Scans the entire project to build the dependency graph.
     * Must be called before analyzeImpact().
     */
    public void buildDependencyGraph(Path projectRoot) throws IOException {
        dependencyGraph.clear();
        usageGraph.clear();

        Path srcDir = projectRoot.resolve("src/main/java");
        if (!Files.exists(srcDir)) {
            srcDir = projectRoot;
        }

        try (Stream<Path> files = Files.walk(srcDir)) {
            files.filter(p -> p.toString().endsWith(".java"))
                 .forEach(this::analyzeFile);
        }

        // Build reverse graph (who depends on class X)
        for (Map.Entry<String, Set<String>> entry : usageGraph.entrySet()) {
            String caller = entry.getKey();
            for (String callee : entry.getValue()) {
                dependencyGraph.computeIfAbsent(callee, k -> new HashSet<>()).add(caller);
            }
        }
    }

    private void analyzeFile(Path javaFile) {
        try {
            String source = Files.readString(javaFile);
            ParseResult<CompilationUnit> result = parser.parse(source);
            if (result.getResult().isEmpty()) return;

            CompilationUnit cu = result.getResult().get();

            for (ClassOrInterfaceDeclaration clazz : cu.findAll(ClassOrInterfaceDeclaration.class)) {
                String className = clazz.getNameAsString();
                Set<String> dependencies = new HashSet<>();

                // Method calls — find what methods this class calls
                for (MethodCallExpr call : clazz.findAll(MethodCallExpr.class)) {
                    call.getScope().ifPresent(scope -> {
                        String scopeType = scope.toString();
                        // Filter out common non-class scopes
                        if (!scopeType.equals("this") && !scopeType.equals("super")
                                && Character.isUpperCase(scopeType.charAt(0))) {
                            dependencies.add(scopeType);
                        }
                    });
                }

                // Extended classes
                for (ClassOrInterfaceType extended : clazz.getExtendedTypes()) {
                    dependencies.add(extended.getNameAsString());
                }

                // Implemented interfaces
                for (ClassOrInterfaceType impl : clazz.getImplementedTypes()) {
                    dependencies.add(impl.getNameAsString());
                }

                // Field types
                clazz.getFields().forEach(field ->
                    field.getVariables().forEach(var -> {
                        String type = var.getType().asString();
                        if (Character.isUpperCase(type.charAt(0)) && !isJdkType(type)) {
                            dependencies.add(type);
                        }
                    })
                );

                usageGraph.put(className, dependencies);
            }
        } catch (Exception e) {
            // Skip files that cannot be parsed
        }
    }

    private boolean isJdkType(String type) {
        return Set.of("String", "Integer", "Long", "Double", "Float", "Boolean",
                "Byte", "Short", "Character", "Object", "List", "Map", "Set",
                "Collection", "Optional", "Stream", "Date", "Instant",
                "LocalDate", "LocalDateTime", "BigDecimal", "BigInteger",
                "UUID", "File", "Path", "Class", "Enum", "Exception",
                "RuntimeException", "IOException", "Void").contains(type);
    }

    /**
     * Performs BFS from the changed class to find all impacted classes
     * up to the configured depth.
     */
    public ImpactResult analyzeImpact(MethodChange change) {
        ImpactResult result = new ImpactResult(change);
        String changedClass = change.getClassName();

        // Level 0 is the changed class itself
        Queue<String> queue = new LinkedList<>();
        Set<String> visited = new HashSet<>();
        Map<String, Integer> levelMap = new HashMap<>();

        queue.add(changedClass);
        visited.add(changedClass);
        levelMap.put(changedClass, 0);

        while (!queue.isEmpty()) {
            String current = queue.poll();
            int currentLevel = levelMap.get(current);

            if (currentLevel > 0) {
                result.addImpactedClass(current, currentLevel);
            }

            if (currentLevel >= maxDepth) continue;

            Set<String> dependents = dependencyGraph.getOrDefault(current, Set.of());
            for (String dependent : dependents) {
                if (!visited.contains(dependent) && !shouldIgnore(dependent)) {
                    visited.add(dependent);
                    queue.add(dependent);
                    levelMap.put(dependent, currentLevel + 1);
                }
            }
        }

        return result;
    }

    private boolean shouldIgnore(String className) {
        return ignorePackages.stream().anyMatch(className::startsWith);
    }

    /**
     * Returns the total number of classes in the dependency graph.
     */
    public int getTotalClasses() {
        Set<String> all = new HashSet<>(dependencyGraph.keySet());
        usageGraph.keySet().forEach(all::add);
        return all.size();
    }

    /**
     * Returns the full dependency graph for debugging/visualization.
     */
    public Map<String, Set<String>> getDependencyGraph() {
        return Collections.unmodifiableMap(dependencyGraph);
    }
}
