package com.testgen.analyzer;

import com.testgen.model.ImpactResult;
import com.testgen.model.MethodChange;
import com.testgen.model.MethodChange.ChangeType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ImpactAnalyzerTest {

    @TempDir
    Path tempDir;

    private void writeJavaFile(String relativePath, String content) throws IOException {
        Path file = tempDir.resolve(relativePath);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    @Test
    @DisplayName("Finds direct dependency (class A calls class B)")
    void findsDirectDependency() throws Exception {
        writeJavaFile("src/main/java/OrderService.java", """
                public class OrderService {
                    public double getTotal() {
                        return PriceCalculator.calculate(10);
                    }
                }
                """);

        writeJavaFile("src/main/java/PriceCalculator.java", """
                public class PriceCalculator {
                    public static double calculate(int qty) {
                        return qty * 9.99;
                    }
                }
                """);

        ImpactAnalyzer analyzer = new ImpactAnalyzer(3, List.of());
        analyzer.buildDependencyGraph(tempDir);

        MethodChange change = new MethodChange(
                "PriceCalculator", "calculate", "calculate(int)",
                ChangeType.BODY_CHANGED, "", "", "PriceCalculator.java");

        ImpactResult result = analyzer.analyzeImpact(change);
        assertTrue(result.getAllImpactedClasses().contains("OrderService"),
                "OrderService should be impacted because it calls PriceCalculator");
    }

    @Test
    @DisplayName("Finds transitive dependency (A calls B, B calls C)")
    void findsTransitiveDependency() throws Exception {
        writeJavaFile("src/main/java/Controller.java", """
                public class Controller {
                    public void handle() { Service.process(); }
                }
                """);

        writeJavaFile("src/main/java/Service.java", """
                public class Service {
                    public static void process() { Repository.save(); }
                }
                """);

        writeJavaFile("src/main/java/Repository.java", """
                public class Repository {
                    public static void save() { }
                }
                """);

        ImpactAnalyzer analyzer = new ImpactAnalyzer(3, List.of());
        analyzer.buildDependencyGraph(tempDir);

        MethodChange change = new MethodChange(
                "Repository", "save", "save()",
                ChangeType.BODY_CHANGED, "", "", "Repository.java");

        ImpactResult result = analyzer.analyzeImpact(change);
        assertTrue(result.getAllImpactedClasses().contains("Service"));
        assertTrue(result.getAllImpactedClasses().contains("Controller"));
    }

    @Test
    @DisplayName("Respects max depth limit")
    void respectsMaxDepth() throws Exception {
        writeJavaFile("src/main/java/A.java", "public class A { void m() { B.x(); } }");
        writeJavaFile("src/main/java/B.java", "public class B { static void x() { C.y(); } }");
        writeJavaFile("src/main/java/C.java", "public class C { static void y() { } }");

        ImpactAnalyzer analyzer = new ImpactAnalyzer(1, List.of());
        analyzer.buildDependencyGraph(tempDir);

        MethodChange change = new MethodChange("C", "y", "y()",
                ChangeType.BODY_CHANGED, "", "", "C.java");

        ImpactResult result = analyzer.analyzeImpact(change);
        assertTrue(result.getAllImpactedClasses().contains("B"), "B should be found at depth 1");
        assertFalse(result.getAllImpactedClasses().contains("A"), "A is at depth 2, should be excluded");
    }

    @Test
    @DisplayName("Returns empty when no dependents exist")
    void returnsEmptyForIsolatedClass() throws Exception {
        writeJavaFile("src/main/java/Standalone.java", """
                public class Standalone {
                    public void doWork() { System.out.println("hi"); }
                }
                """);

        ImpactAnalyzer analyzer = new ImpactAnalyzer(3, List.of());
        analyzer.buildDependencyGraph(tempDir);

        MethodChange change = new MethodChange("Standalone", "doWork", "doWork()",
                ChangeType.BODY_CHANGED, "", "", "Standalone.java");

        ImpactResult result = analyzer.analyzeImpact(change);
        assertTrue(result.getAllImpactedClasses().isEmpty());
    }

    @Test
    @DisplayName("Counts total classes in dependency graph")
    void countsTotalClasses() throws Exception {
        writeJavaFile("src/main/java/X.java", "public class X { void a() { Y.b(); } }");
        writeJavaFile("src/main/java/Y.java", "public class Y { static void b() { } }");

        ImpactAnalyzer analyzer = new ImpactAnalyzer(3, List.of());
        analyzer.buildDependencyGraph(tempDir);

        assertTrue(analyzer.getTotalClasses() >= 2);
    }
}
