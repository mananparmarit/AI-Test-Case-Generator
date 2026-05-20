package com.testgen.model;

import java.util.*;

/**
 * Holds the result of impact analysis — all classes and methods
 * affected by a code change, organized by priority level.
 */
public class ImpactResult {

    private final MethodChange sourceChange;
    private final Map<Integer, Set<String>> impactedClassesByLevel;
    private final Set<String> allImpactedClasses;

    public ImpactResult(MethodChange sourceChange) {
        this.sourceChange = sourceChange;
        this.impactedClassesByLevel = new TreeMap<>();
        this.allImpactedClasses = new LinkedHashSet<>();
    }

    public void addImpactedClass(String className, int level) {
        impactedClassesByLevel.computeIfAbsent(level, k -> new LinkedHashSet<>()).add(className);
        allImpactedClasses.add(className);
    }

    public MethodChange getSourceChange() { return sourceChange; }
    public Map<Integer, Set<String>> getImpactedClassesByLevel() { return impactedClassesByLevel; }
    public Set<String> getAllImpactedClasses() { return allImpactedClasses; }

    public int getTotalImpactedClasses() {
        return allImpactedClasses.size();
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("Impact of ").append(sourceChange).append(":\n");
        for (Map.Entry<Integer, Set<String>> entry : impactedClassesByLevel.entrySet()) {
            sb.append("  Level ").append(entry.getKey()).append(": ").append(entry.getValue()).append("\n");
        }
        return sb.toString();
    }
}
