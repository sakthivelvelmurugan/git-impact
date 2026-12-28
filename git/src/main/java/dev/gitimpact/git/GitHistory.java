package dev.gitimpact.git;

import dev.gitimpact.core.History;
import dev.gitimpact.core.PathRules;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.revwalk.RevTree;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.TreeFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

/** Reads commit and tree objects only. No working tree, blob diffs or rename detection. */
public final class GitHistory {
    private GitHistory() {}

    public static Set<String> filesAt(Repository repository, ObjectId revision) throws IOException {
        try (RevWalk walk = new RevWalk(repository)) {
            return inventory(repository, walk.parseCommit(revision).getTree());
        }
    }

    public static History read(Repository repository, ObjectId revision) throws IOException {
        try (RevWalk walk = new RevWalk(repository)) {
            RevCommit current = walk.parseCommit(revision);
            Set<String> files = inventory(repository, current.getTree());
            var changes = new ArrayList<History.Change>();

            for (int visited = 0; visited < PathRules.MAX_COMMITS && current.getParentCount() > 0; visited++) {
                RevCommit parent = walk.parseCommit(current.getParent(0));
                if (current.getParentCount() == 1) {
                    Set<String> paths = changedPaths(repository, parent.getTree(), current.getTree());
                    if (!paths.isEmpty()) {
                        var commit = new History.Commit(current.name(),
                                current.getCommitterIdent().getWhenAsInstant(), current.getShortMessage());
                        changes.add(new History.Change(commit, paths));
                    }
                }
                current.disposeBody();
                current = parent;
            }
            return new History(revision.name(), changes, files);
        }
    }

    private static Set<String> inventory(Repository repository, RevTree tree) throws IOException {
        Set<String> paths = new HashSet<>();
        try (TreeWalk walk = new TreeWalk(repository)) {
            walk.addTree(tree);
            walk.setRecursive(true);
            while (walk.next()) {
                String path = walk.getPathString();
                if (!PathRules.ignored(path)) {
                    paths.add(path);
                }
            }
        }
        return paths;
    }

    private static Set<String> changedPaths(Repository repository, RevTree before, RevTree after)
            throws IOException {
        Set<String> paths = new HashSet<>();
        try (TreeWalk walk = new TreeWalk(repository)) {
            walk.addTree(before);
            walk.addTree(after);
            walk.setRecursive(true);
            walk.setFilter(TreeFilter.ANY_DIFF);
            int touched = 0;
            while (walk.next()) {
                // Count deleted and ignored paths against the noise budget before filtering.
                if (++touched > PathRules.MAX_TOUCHED_PATHS) {
                    return Set.of();
                }
                if (walk.getRawMode(1) != 0) {
                    String path = walk.getPathString();
                    if (!PathRules.ignored(path)) {
                        paths.add(path);
                    }
                }
            }
        }
        return paths;
    }
}
