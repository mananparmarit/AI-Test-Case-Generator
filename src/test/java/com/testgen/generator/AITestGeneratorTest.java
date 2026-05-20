package com.testgen.generator;

import com.testgen.config.AppConfig;
import com.testgen.model.ImpactResult;
import com.testgen.model.MethodChange;
import com.testgen.model.MethodChange.ChangeType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AITestGeneratorTest {

    private AITestGenerator generator;

    @BeforeEach
    void setUp() {
        generator = new AITestGenerator(AppConfig.defaults());
    }

    @Test
    @DisplayName("Builds structured prompt with class, method, and change type")
    void buildsPromptWithAllFields() {
        MethodChange change = new MethodChange(
                "OrderService", "calculateTotal", "calculateTotal(int, double)",
                ChangeType.BODY_CHANGED,
                "public double calculateTotal(int qty, double price) { return qty * price; }",
                "public double calculateTotal(int qty, double price) { return qty * price * 1.1; }",
                "src/main/java/com/example/OrderService.java");

        ImpactResult impact = new ImpactResult(change);
        impact.addImpactedClass("ShoppingCart", 1);
        impact.addImpactedClass("PaymentService", 2);

        String prompt = generator.buildPrompt(change, impact);

        assertTrue(prompt.contains("CLASS: OrderService"));
        assertTrue(prompt.contains("METHOD: calculateTotal(int, double)"));
        assertTrue(prompt.contains("CHANGE TYPE: BODY_CHANGED"));
        assertTrue(prompt.contains("ShoppingCart"));
        assertTrue(prompt.contains("PaymentService"));
        assertTrue(prompt.contains("JUnit 5"));
    }

    @Test
    @DisplayName("Prompt includes method code")
    void promptIncludesMethodCode() {
        MethodChange change = new MethodChange(
                "Calculator", "add", "add(int, int)",
                ChangeType.ADDED, "",
                "public int add(int a, int b) { return a + b; }",
                "Calculator.java");

        String prompt = generator.buildPrompt(change, new ImpactResult(change));
        assertTrue(prompt.contains("return a + b"));
    }

    @Test
    @DisplayName("Prompt includes edge case and null check requirements")
    void promptIncludesTestRequirements() {
        MethodChange change = new MethodChange(
                "Service", "process", "process()",
                ChangeType.ADDED, "", "public void process() {}", "Service.java");

        String prompt = generator.buildPrompt(change, new ImpactResult(change));
        assertTrue(prompt.contains("edge case"));
        assertTrue(prompt.contains("null"));
        assertTrue(prompt.contains("boundary"));
    }
}
