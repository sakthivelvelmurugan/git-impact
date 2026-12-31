package dev.gitimpact.git;

import dev.gitimpact.core.CoChangeEngine;
import dev.gitimpact.core.ImpactReport;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.revwalk.RevWalk;
import org.eclipse.jgit.revwalk.filter.RevFilter;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.treewalk.TreeWalk;
import org.eclipse.jgit.treewalk.filter.TreeFilter;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

/** Read only committed objects. Neither the index nor the checked-out branch enters the PR report. */
public final class PullRequestCheck {
    private PullRequestCheck() {}

    public record Result(String cutoff, String head, ImpactReport report) {}

    public static Result run(Path directory, String base, String head, Set<String> pathFilter) throws IOException {
        if (!Files.isDirectory(directory)) throw new IllegalArgumentException("Invalid repository directory.");
        var builder = new FileRepositoryBuilder().findGitDir(directory.toRealPath().toFile());
        if (builder.getGitDir() == null) throw new IllegalArgumentException("No Git repository found.");
        try (Repository repo = builder.setMustExist(true).build();
             RevWalk walk = new RevWalk(repo);
             TreeWalk diff = new TreeWalk(repo)) {
            ObjectId baseId = repo.resolve(base + "^{commit}");
            ObjectId headId = repo.resolve(head + "^{commit}");
            if (baseId == null || headId == null) {
                throw new IllegalArgumentException("Base or head revision could not be resolved.");
            }
            var tip = walk.parseCommit(headId);
            walk.setRevFilter(RevFilter.MERGE_BASE);
            walk.markStart(walk.parseCommit(baseId));
            walk.markStart(tip);
            var common = walk.next();
            if (common == null) throw new IllegalArgumentException("No common history. Fetch both branches in full.");

            Set<String> selected = new HashSet<>();
            Set<String> excluded = new HashSet<>();
            diff.addTree(common.getTree());
            diff.addTree(tip.getTree());
            diff.setRecursive(true);
            diff.setFilter(TreeFilter.ANY_DIFF);
            while (diff.next()) {
                String path = diff.getPathString();
                if (diff.getRawMode(1) == 0 || (pathFilter != null && !pathFilter.contains(path))) {
                    excluded.add(path);
                } else {
                    selected.add(path);
                }
            }
            var history = GitHistory.read(repo, common);
            return new Result(common.name(), tip.name(), new CoChangeEngine().analyze(history, selected, excluded));
        }
    }
}
