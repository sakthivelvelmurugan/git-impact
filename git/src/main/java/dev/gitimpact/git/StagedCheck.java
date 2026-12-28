package dev.gitimpact.git;

import dev.gitimpact.core.CoChangeEngine;
import dev.gitimpact.core.History;
import dev.gitimpact.core.ImpactReport;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheIterator;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.EmptyTreeIterator;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.TreeFilter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** A read-only comparison of a single resolved HEAD with the on-disk Git index. */
public final class StagedCheck {
    private StagedCheck() {}

    public static ImpactReport run(Path directory) throws IOException {
        if (!Files.isDirectory(directory)) {
            throw new IllegalArgumentException("Directory does not exist or is inaccessible: " + directory);
        }
        var builder = new FileRepositoryBuilder().findGitDir(directory.toRealPath().toFile());
        if (builder.getGitDir() == null) {
            throw new IllegalArgumentException("No Git repository found in or above " + directory);
        }
        try (Repository repository = builder.setMustExist(true).build()) {
            if (repository.isBare()) {
                throw new IllegalArgumentException("A staged check requires a Git working tree.");
            }
            return checkIndex(repository);
        }
    }

    private static ImpactReport checkIndex(Repository repository) throws IOException {
        ObjectId head = repository.resolve(Constants.HEAD);
        DirCache index = repository.readDirCache();
        if (index.hasUnmergedPaths()) {
            throw new IOException("Resolve index conflicts before checking staged changes.");
        }

        Set<String> selected = new HashSet<>();
        Set<String> deleted = new HashSet<>();
        try (var commits = new RevWalk(repository); var diff = new TreeWalk(repository)) {
            if (head == null) {
                diff.addTree(new EmptyTreeIterator());
            } else {
                diff.addTree(commits.parseCommit(head).getTree());
            }
            diff.addTree(new DirCacheIterator(index));
            diff.setRecursive(true);
            diff.setFilter(TreeFilter.ANY_DIFF);
            while (diff.next()) {
                var entry = diff.getTree(1, DirCacheIterator.class);
                if (entry == null) {
                    deleted.add(diff.getPathString());
                } else if (!entry.getDirCacheEntry().isIntentToAdd()) {
                    selected.add(diff.getPathString());
                }
            }
        }
        if (selected.isEmpty() && deleted.isEmpty()) {
            return new ImpactReport(ImpactReport.Outcome.NO_CHANGES, List.of());
        }
        if (head == null) {
            return new ImpactReport(ImpactReport.Outcome.NO_HISTORY, List.of());
        }
        History history = GitHistory.read(repository, head);
        return new CoChangeEngine().analyze(history, selected, deleted);
    }
}
