package com.testgen.model;

/**
 * Represents a single AI-generated JUnit test class.
 */
public class GeneratedTest {

    private final String className;
    private final String packageName;
    private final String testCode;
    private final String targetMethod;
    private final boolean compilable;

    public GeneratedTest(String className, String packageName, String testCode,
                         String targetMethod, boolean compilable) {
        this.className = className;
        this.packageName = packageName;
        this.testCode = testCode;
        this.targetMethod = targetMethod;
        this.compilable = compilable;
    }

    public String getClassName() { return className; }
    public String getPackageName() { return packageName; }
    public String getTestCode() { return testCode; }
    public String getTargetMethod() { return targetMethod; }
    public boolean isCompilable() { return compilable; }

    public String getFullClassName() {
        return packageName.isEmpty() ? className : packageName + "." + className;
    }

    public String getRelativeFilePath() {
        String packagePath = packageName.replace('.', '/');
        if (packagePath.isEmpty()) {
            return className + ".java";
        }
        return packagePath + "/" + className + ".java";
    }
}
