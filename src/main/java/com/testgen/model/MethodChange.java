package com.testgen.model;

/**
 * Represents a detected change in a Java method between two versions.
 */
public class MethodChange {

    public enum ChangeType {
        ADDED,
        REMOVED,
        SIGNATURE_CHANGED,
        BODY_CHANGED
    }

    private final String className;
    private final String methodName;
    private final String methodSignature;
    private final ChangeType changeType;
    private final String oldCode;
    private final String newCode;
    private final String filePath;

    public MethodChange(String className, String methodName, String methodSignature,
                        ChangeType changeType, String oldCode, String newCode, String filePath) {
        this.className = className;
        this.methodName = methodName;
        this.methodSignature = methodSignature;
        this.changeType = changeType;
        this.oldCode = oldCode;
        this.newCode = newCode;
        this.filePath = filePath;
    }

    public String getClassName() { return className; }
    public String getMethodName() { return methodName; }
    public String getMethodSignature() { return methodSignature; }
    public ChangeType getChangeType() { return changeType; }
    public String getOldCode() { return oldCode; }
    public String getNewCode() { return newCode; }
    public String getFilePath() { return filePath; }

    public String getFullyQualifiedName() {
        return className + "." + methodName;
    }

    @Override
    public String toString() {
        return changeType + ": " + className + "." + methodSignature;
    }
}
