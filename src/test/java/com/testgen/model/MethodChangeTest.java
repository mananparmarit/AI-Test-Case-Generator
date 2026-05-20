package com.testgen.model;

import com.testgen.model.MethodChange.ChangeType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MethodChangeTest {

    @Test
    @DisplayName("getFullyQualifiedName returns ClassName.methodName")
    void fullyQualifiedName() {
        MethodChange change = new MethodChange(
                "OrderService", "calculateTotal", "calculateTotal(int)",
                ChangeType.ADDED, "", "", "OrderService.java");

        assertEquals("OrderService.calculateTotal", change.getFullyQualifiedName());
    }

    @Test
    @DisplayName("toString includes change type, class, and signature")
    void toStringFormat() {
        MethodChange change = new MethodChange(
                "Calculator", "add", "add(int, int)",
                ChangeType.BODY_CHANGED, "old", "new", "Calculator.java");

        String str = change.toString();
        assertTrue(str.contains("BODY_CHANGED"));
        assertTrue(str.contains("Calculator"));
        assertTrue(str.contains("add(int, int)"));
    }

    @Test
    @DisplayName("All getters return correct values")
    void gettersWork() {
        MethodChange change = new MethodChange(
                "Svc", "run", "run(String)",
                ChangeType.SIGNATURE_CHANGED, "old", "new", "Svc.java");

        assertEquals("Svc", change.getClassName());
        assertEquals("run", change.getMethodName());
        assertEquals("run(String)", change.getMethodSignature());
        assertEquals(ChangeType.SIGNATURE_CHANGED, change.getChangeType());
        assertEquals("old", change.getOldCode());
        assertEquals("new", change.getNewCode());
        assertEquals("Svc.java", change.getFilePath());
    }
}
