package dev.gitimpact.git;

import dev.gitimpact.core.History;
import dev.gitimpact.core.PathRules;
import org.eclipse.jgit.dircache.DirCache;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.internal.storage.dfs.DfsRepositoryDescription;
import org.eclipse.jgit.internal.storage.dfs.InMemoryRepository;
import org.eclipse.jgit.lib.CommitBuilder;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.ObjectInserter;
import org.eclipse.jgit.lib.PersonIdent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class GitHistoryTest {
    private final InMemoryRepository repo = new InMemoryRepository(new DfsRepositoryDescription("test"));
    private final ObjectInserter inserter = repo.newObjectInserter();

    @AfterEach
    void close() {
        inserter.close();
        repo.close();
    }

    @Test
    void ignoresRootMergeAndSideBranchAndHonorsCutoff() throws Exception {
        ObjectId root = commit("root", Set.of("readme"));
        ObjectId left = commit("main", Set.of("readme", "A"), root);
        ObjectId right = commit("side", Set.of("readme", "B"), root);
        ObjectId merge = commit("merge", Set.of("readme", "A", "B"), left, right);
        ObjectId tip = commit("tip", Set.of("readme", "A", "B", "C"), merge);
        inserter.flush();

        History history = GitHistory.read(repo, tip);
        assertEquals(tip.name(), history.revision());
        assertEquals(List.of("tip", "main"), history.changes().stream().map(c -> c.commit().subject()).toList());
        assertEquals(Set.of("C"), history.changes().getFirst().paths());
        assertEquals(Set.of("A", "readme"), GitHistory.read(repo, left).files());
        assertTrue(GitHistory.read(repo, root).changes().isEmpty());
    }

    @Test
    void treatsRenameAsNewPathAndDropsDeletionOnlyCommit() throws Exception {
        ObjectId root = commit("root", Set.of("src/Old.java", "obsolete"));
        ObjectId rename = commit("rename", Set.of("src/New.java", "obsolete"), root);
        ObjectId delete = commit("delete", Set.of("src/New.java"), rename);
        inserter.flush();

        History history = GitHistory.read(repo, delete);
        assertEquals(1, history.changes().size());
        assertEquals(Set.of("src/New.java"), history.changes().getFirst().paths());
        assertEquals(history.files(), history.changes().getFirst().paths());
    }

    @Test
    void appliesFiftyPathBoundaryBeforeDiscardingNoiseAndDeletions() throws Exception {
        ObjectId root = commit("root", Set.of());
        Set<String> paths = new HashSet<>();
        paths.add("src/Foo.java");
        for (int i = 1; i < 50; i++) {
            paths.add("target/file" + i);
        }
        ObjectId withinLimit = commit("50 paths", paths, root);
        ObjectId tooLarge = commit("50 deleted plus one added", Set.of("Other.java"), withinLimit);
        inserter.flush();

        History history = GitHistory.read(repo, tooLarge);
        assertEquals(1, history.changes().size());
        assertEquals("50 paths", history.changes().getFirst().commit().subject());
        assertEquals(Set.of("src/Foo.java"), history.changes().getFirst().paths());
        assertEquals(Set.of("src/Foo.java"), GitHistory.read(repo, withinLimit).files());
    }

    @Test
    void boundsVisitedCommitsEvenWhenMostHaveNoEligiblePaths() throws Exception {
        ObjectId root = commit("root", Set.of());
        ObjectId tip = commit("outside limit", Set.of("A"), root);
        Set<String> paths = Set.of("A", "B");
        for (int i = 0; i < PathRules.MAX_COMMITS; i++) {
            tip = commit("change " + i, paths, tip);
        }
        inserter.flush();
        History history = GitHistory.read(repo, tip);
        assertEquals(1, history.changes().size());
        assertEquals("change 0", history.changes().getFirst().commit().subject());
    }

    // Same blob for all paths to exercise real renames and unchanged files.
    private ObjectId commit(String subject, Set<String> files, ObjectId... parents) throws IOException {
        DirCache cache = DirCache.newInCore();
        var builder = cache.builder();
        ObjectId content = inserter.insert(Constants.OBJ_BLOB, new byte[] {42});
        for (String file : files) {
            var entry = new DirCacheEntry(file);
            entry.setFileMode(FileMode.REGULAR_FILE);
            entry.setObjectId(content);
            builder.add(entry);
        }
        builder.finish();
        var who = new PersonIdent("Demo", "demo@example.org", Instant.EPOCH, ZoneOffset.UTC);
        var commit = new CommitBuilder();
        commit.setParentIds(parents);
        commit.setTreeId(cache.writeTree(inserter));
        commit.setMessage(subject);
        commit.setAuthor(who);
        commit.setCommitter(who);
        return inserter.insert(commit);
    }
}
