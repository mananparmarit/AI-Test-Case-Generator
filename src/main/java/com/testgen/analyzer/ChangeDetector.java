package com.testgen.analyzer;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.testgen.model.MethodChange;
import com.testgen.model.MethodChange.ChangeType;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Detects changes between two versions of a Java source file
 * using Abstract Syntax Tree (AST) comparison via JavaParser.
 *
 * Unlike text-based diffs, AST comparison ignores cosmetic changes
 * (comments, formatting, whitespace) and focuses on structural
 * and logical modifications.
 */
public class ChangeDetector {

    private final JavaParser parser;

    public ChangeDetector() {
        this.parser = new JavaParser();
    }

    /**
     * Compares old and new versions of a Java file and returns
     * a list of detected method-level changes.
     */
    public List<MethodChange> detectChanges(String oldSource, String newSource, String filePath) {
        List<MethodChange> changes = new ArrayList<>();

        CompilationUnit oldCu = parse(oldSource);
        CompilationUnit newCu = parse(newSource);

        if (oldCu == null && newCu == null) {
            return changes;
        }

        // New file — all methods are ADDED
        if (oldCu == null && newCu != null) {
            for (ClassOrInterfaceDeclaration clazz : newCu.findAll(ClassOrInterfaceDeclaration.class)) {
                for (MethodDeclaration method : clazz.getMethods()) {
                    changes.add(createChange(clazz, method, ChangeType.ADDED, "", method.toString(), filePath));
                }
            }
            return changes;
        }

        // Deleted file — all methods are REMOVED
        if (oldCu != null && newCu == null) {
            for (ClassOrInterfaceDeclaration clazz : oldCu.findAll(ClassOrInterfaceDeclaration.class)) {
                for (MethodDeclaration method : clazz.getMethods()) {
                    changes.add(createChange(clazz, method, ChangeType.REMOVED, method.toString(), "", filePath));
                }
            }
            return changes;
        }

        Map<String, Map<String, MethodDeclaration>> oldMethods = extractMethods(oldCu);
        Map<String, Map<String, MethodDeclaration>> newMethods = extractMethods(newCu);

        Set<String> allClasses = new HashSet<>();
        allClasses.addAll(oldMethods.keySet());
        allClasses.addAll(newMethods.keySet());

        for (String className : allClasses) {
            Map<String, MethodDeclaration> oldClassMethods = oldMethods.getOrDefault(className, Map.of());
            Map<String, MethodDeclaration> newClassMethods = newMethods.getOrDefault(className, Map.of());

            Set<String> allMethodSigs = new HashSet<>();
            allMethodSigs.addAll(oldClassMethods.keySet());
            allMethodSigs.addAll(newClassMethods.keySet());

            for (String sig : allMethodSigs) {
                MethodDeclaration oldMethod = oldClassMethods.get(sig);
                MethodDeclaration newMethod = newClassMethods.get(sig);

                if (oldMethod == null && newMethod != null) {
                    changes.add(new MethodChange(
                            className, newMethod.getNameAsString(), sig,
                            ChangeType.ADDED, "", newMethod.toString(), filePath));
                } else if (oldMethod != null && newMethod == null) {
                    // Check if method was renamed (signature changed)
                    Optional<MethodDeclaration> renamedCandidate = findRenamedMethod(oldMethod, newClassMethods);
                    if (renamedCandidate.isPresent()) {
                        String newSig = getMethodSignature(renamedCandidate.get());
                        changes.add(new MethodChange(
                                className, renamedCandidate.get().getNameAsString(), newSig,
                                ChangeType.SIGNATURE_CHANGED, oldMethod.toString(),
                                renamedCandidate.get().toString(), filePath));
                    } else {
                        changes.add(new MethodChange(
                                className, oldMethod.getNameAsString(), sig,
                                ChangeType.REMOVED, oldMethod.toString(), "", filePath));
                    }
                } else if (oldMethod != null && newMethod != null) {
                    if (hasBodyChanged(oldMethod, newMethod)) {
                        changes.add(new MethodChange(
                                className, newMethod.getNameAsString(), sig,
                                ChangeType.BODY_CHANGED, oldMethod.toString(),
                                newMethod.toString(), filePath));
                    }
                }
            }
        }

        return changes;
    }

    /**
     * Compare method bodies ignoring whitespace and comment differences.
     */
    private boolean hasBodyChanged(MethodDeclaration oldMethod, MethodDeclaration newMethod) {
        String oldBody = oldMethod.getBody().map(Object::toString).orElse("");
        String newBody = newMethod.getBody().map(Object::toString).orElse("");

        String oldNormalized = normalizeCode(oldBody);
        String newNormalized = normalizeCode(newBody);

        return !oldNormalized.equals(newNormalized);
    }

    private String normalizeCode(String code) {
        return code.replaceAll("\\s+", " ")
                   .replaceAll("/\\*.*?\\*/", "")
                   .replaceAll("//.*", "")
                   .trim();
    }

    private Optional<MethodDeclaration> findRenamedMethod(MethodDeclaration oldMethod,
                                                           Map<String, MethodDeclaration> newMethods) {
        String oldBodyNorm = oldMethod.getBody().map(b -> normalizeCode(b.toString())).orElse("");
        if (oldBodyNorm.isEmpty()) return Optional.empty();

        for (MethodDeclaration candidate : newMethods.values()) {
            String candidateBodyNorm = candidate.getBody().map(b -> normalizeCode(b.toString())).orElse("");
            if (oldBodyNorm.equals(candidateBodyNorm) &&
                candidate.getType().equals(oldMethod.getType())) {
                return Optional.of(candidate);
            }
        }
        return Optional.empty();
    }

    /**
     * Extracts all methods from a CompilationUnit, organized by class name.
     * Key: className -> (methodSignature -> MethodDeclaration)
     */
    private Map<String, Map<String, MethodDeclaration>> extractMethods(CompilationUnit cu) {
        Map<String, Map<String, MethodDeclaration>> result = new LinkedHashMap<>();

        for (ClassOrInterfaceDeclaration clazz : cu.findAll(ClassOrInterfaceDeclaration.class)) {
            String className = clazz.getNameAsString();
            Map<String, MethodDeclaration> methods = new LinkedHashMap<>();

            for (MethodDeclaration method : clazz.getMethods()) {
                String sig = getMethodSignature(method);
                methods.put(sig, method);
            }

            result.put(className, methods);
        }

        return result;
    }

    /**
     * Builds a unique signature string for a method:
     * e.g., "calculatePrice(int, int)" or "getName()"
     */
    private String getMethodSignature(MethodDeclaration method) {
        String params = method.getParameters().stream()
                .map(p -> p.getType().asString())
                .collect(Collectors.joining(", "));
        return method.getNameAsString() + "(" + params + ")";
    }

    private MethodChange createChange(ClassOrInterfaceDeclaration clazz, MethodDeclaration method,
                                       ChangeType type, String oldCode, String newCode, String filePath) {
        return new MethodChange(
                clazz.getNameAsString(),
                method.getNameAsString(),
                getMethodSignature(method),
                type, oldCode, newCode, filePath);
    }

    private CompilationUnit parse(String source) {
        if (source == null || source.isBlank()) return null;
        try {
            ParseResult<CompilationUnit> result = parser.parse(source);
            return result.getResult().orElse(null);
        } catch (Exception e) {
            System.err.println("Warning: Failed to parse source: " + e.getMessage());
            return null;
        }
    }
}
