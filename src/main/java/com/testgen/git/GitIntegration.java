package com.testgen.git;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.api.Status;
import org.eclipse.jgit.diff.DiffEntry;
import org.eclipse.jgit.diff.DiffFormatter;
import org.eclipse.jgit.lib.*;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevTree;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.AbstractTreeIterator;
import org.eclipse.jgit.treewalk.CanonicalTreeParser;
import org.eclipse.jgit.treewalk.FileTreeIterator;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.PathSuffixFilter;

import java.io.*;
import java.nio.file.Path;
import java.util.*;

/**
 * Integrates with Git via JGit to detect changed Java files,
 * retrieve old/new file versions, and stage generated test files.
 */
public class GitIntegration {

    private final Repository repository;
    private final Git git;

    public GitIntegration(Path projectRoot) throws IOException {
        FileRepositoryBuilder builder = new FileRepositoryBuilder();
        this.repository = builder.setGitDir(projectRoot.resolve(".git").toFile())
                .readEnvironment()
                .findGitDir()
                .build();
        this.git = new Git(repository);
    }

    /**
     * Returns the list of Java files that have been staged (cached) for commit.
     */
    public List<String> getStagedJavaFiles() throws Exception {
        Status status = git.status().call();
        List<String> javaFiles = new ArrayList<>();

        for (String file : status.getChanged()) {
            if (file.endsWith(".java")) javaFiles.add(file);
        }
        for (String file : status.getAdded()) {
            if (file.endsWith(".java")) javaFiles.add(file);
        }
        for (String file : status.getModified()) {
            if (file.endsWith(".java")) javaFiles.add(file);
        }

        return javaFiles;
    }

    /**
     * Returns Java files changed between the last commit (HEAD) and the
     * current working directory using a FileTreeIterator.
     */
    public List<String> getChangedJavaFiles() throws Exception {
        List<String> javaFiles = new ArrayList<>();

        ObjectId head = repository.resolve("HEAD");
        if (head == null) return javaFiles;

        try (RevWalk walk = new RevWalk(repository)) {
            RevCommit commit = walk.parseCommit(head);

            AbstractTreeIterator oldTree = prepareTreeParser(commit);
            FileTreeIterator workingTree = new FileTreeIterator(repository);

            DiffFormatter df = new DiffFormatter(new ByteArrayOutputStream());
            df.setRepository(repository);
            df.setPathFilter(PathSuffixFilter.create(".java"));

            List<DiffEntry> diffs = df.scan(oldTree, workingTree);
            for (DiffEntry diff : diffs) {
                String path = diff.getChangeType() == DiffEntry.ChangeType.DELETE
                        ? diff.getOldPath()
                        : diff.getNewPath();
                if (path.endsWith(".java")) {
                    javaFiles.add(path);
                }
            }

            df.close();
        }

        return javaFiles;
    }

    /**
     * Retrieves the content of a file from the last commit (HEAD).
     * Returns null if the file does not exist in HEAD (new file).
     */
    public String getFileContentAtHead(String filePath) {
        try {
            ObjectId head = repository.resolve("HEAD");
            if (head == null) return null;

            try (RevWalk walk = new RevWalk(repository)) {
                RevCommit commit = walk.parseCommit(head);
                RevTree tree = commit.getTree();

                try (TreeWalk treeWalk = TreeWalk.forPath(repository, filePath, tree)) {
                    if (treeWalk == null) return null;
                    ObjectId blobId = treeWalk.getObjectId(0);
                    ObjectLoader loader = repository.open(blobId);
                    return new String(loader.getBytes());
                }
            }
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Stages (git add) the specified files for commit.
     */
    public void stageFiles(List<Path> files, Path projectRoot) throws Exception {
        for (Path file : files) {
            String relativePath = projectRoot.relativize(file).toString().replace('\\', '/');
            git.add().addFilepattern(relativePath).call();
        }
    }

    private AbstractTreeIterator prepareTreeParser(RevCommit commit) throws IOException {
        RevTree tree = commit.getTree();
        CanonicalTreeParser treeParser = new CanonicalTreeParser();
        try (ObjectReader reader = repository.newObjectReader()) {
            treeParser.reset(reader, tree);
        }
        return treeParser;
    }

    public void close() {
        git.close();
        repository.close();
    }
}
