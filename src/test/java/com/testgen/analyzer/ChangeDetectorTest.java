package com.testgen.analyzer;

import com.testgen.model.MethodChange;
import com.testgen.model.MethodChange.ChangeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ChangeDetectorTest {

    private ChangeDetector detector;

    @BeforeEach
    void setUp() {
        detector = new ChangeDetector();
    }

    @Test
    @DisplayName("Detects new method as ADDED")
    void detectsNewMethod() {
        String oldCode = """
                public class Calculator {
                    public int add(int a, int b) { return a + b; }
                }
                """;
        String newCode = """
                public class Calculator {
                    public int add(int a, int b) { return a + b; }
                    public int subtract(int a, int b) { return a - b; }
                }
                """;

        List<MethodChange> changes = detector.detectChanges(oldCode, newCode, "Calculator.java");

        assertEquals(1, changes.size());
        assertEquals("subtract", changes.get(0).getMethodName());
        assertEquals(ChangeType.ADDED, changes.get(0).getChangeType());
    }

    @Test
    @DisplayName("Detects removed method as REMOVED")
    void detectsRemovedMethod() {
        String oldCode = """
                public class Calculator {
                    public int add(int a, int b) { return a + b; }
                    public int multiply(int a, int b) { return a * b; }
                }
                """;
        String newCode = """
                public class Calculator {
                    public int add(int a, int b) { return a + b; }
                }
                """;

        List<MethodChange> changes = detector.detectChanges(oldCode, newCode, "Calculator.java");

        assertEquals(1, changes.size());
        assertEquals("multiply", changes.get(0).getMethodName());
        assertEquals(ChangeType.REMOVED, changes.get(0).getChangeType());
    }

    @Test
    @DisplayName("Detects body change as BODY_CHANGED")
    void detectsBodyChange() {
        String oldCode = """
                public class Calculator {
                    public int add(int a, int b) { return a + b; }
                }
                """;
        String newCode = """
                public class Calculator {
                    public int add(int a, int b) { return a + b + 1; }
                }
                """;

        List<MethodChange> changes = detector.detectChanges(oldCode, newCode, "Calculator.java");

        assertEquals(1, changes.size());
        assertEquals("add", changes.get(0).getMethodName());
        assertEquals(ChangeType.BODY_CHANGED, changes.get(0).getChangeType());
    }

    @Test
    @DisplayName("Ignores comment-only changes")
    void ignoresCommentChanges() {
        String oldCode = """
                public class Calculator {
                    // old comment
                    public int add(int a, int b) { return a + b; }
                }
                """;
        String newCode = """
                public class Calculator {
                    // new comment
                    public int add(int a, int b) { return a + b; }
                }
                """;

        List<MethodChange> changes = detector.detectChanges(oldCode, newCode, "Calculator.java");
        assertTrue(changes.isEmpty(), "Comment-only changes should be ignored");
    }

    @Test
    @DisplayName("Handles new file (all methods ADDED)")
    void handlesNewFile() {
        String newCode = """
                public class Calculator {
                    public int add(int a, int b) { return a + b; }
                    public int subtract(int a, int b) { return a - b; }
                }
                """;

        List<MethodChange> changes = detector.detectChanges(null, newCode, "Calculator.java");

        assertEquals(2, changes.size());
        assertTrue(changes.stream().allMatch(c -> c.getChangeType() == ChangeType.ADDED));
    }

    @Test
    @DisplayName("Handles deleted file (all methods REMOVED)")
    void handlesDeletedFile() {
        String oldCode = """
                public class Calculator {
                    public int add(int a, int b) { return a + b; }
                }
                """;

        List<MethodChange> changes = detector.detectChanges(oldCode, null, "Calculator.java");

        assertEquals(1, changes.size());
        assertEquals(ChangeType.REMOVED, changes.get(0).getChangeType());
    }

    @Test
    @DisplayName("Returns empty for both null sources")
    void returnsEmptyForBothNull() {
        List<MethodChange> changes = detector.detectChanges(null, null, "Calculator.java");
        assertTrue(changes.isEmpty());
    }

    @Test
    @DisplayName("Returns empty for identical code")
    void returnsEmptyForIdenticalCode() {
        String code = """
                public class Calculator {
                    public int add(int a, int b) { return a + b; }
                }
                """;

        List<MethodChange> changes = detector.detectChanges(code, code, "Calculator.java");
        assertTrue(changes.isEmpty());
    }
}
