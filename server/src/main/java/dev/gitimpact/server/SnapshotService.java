package dev.gitimpact.server;

import dev.gitimpact.core.CoChangeEngine;
import dev.gitimpact.core.History;
import dev.gitimpact.core.ImpactReport;
import dev.gitimpact.git.GitHistory;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.util.*;

@Service
public class SnapshotService {
    private final JdbcTemplate db;
    private final Path root;
    private final CoChangeEngine engine = new CoChangeEngine();

    public SnapshotService(JdbcTemplate db, @Value("${gitimpact.import-root}") String root) {
        this.db = db;
        this.root = Path.of(root).toAbsolutePath().normalize();
    }

    public List<String> repositories() throws IOException {
        if (!Files.isDirectory(root)) return List.of();
        var result = new ArrayList<String>();
        Path realRoot = root.toRealPath();
        if (PathGuard.isCheckout(realRoot)) result.add(".");
        try (var children = Files.list(realRoot)) {
            children.filter(PathGuard::isCheckout).map(p -> p.getFileName().toString())
                    .sorted().limit(200).forEach(result::add);
        }
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public ApiModels.ImportResponse importRepository(ApiModels.ImportRequest request) throws IOException {
        if (request.path() == null || request.path().isBlank()) {
            throw new IllegalArgumentException("Enter a repository directory.");
        }
        Path folder = PathGuard.resolve(root, Path.of(request.path()));
        if (!PathGuard.isCheckout(folder)) {
            throw new IllegalArgumentException("Choose a Git checkout with its own .git directory.");
        }
        String revision = request.revision();
        if (revision == null || revision.isBlank()) revision = "HEAD";
        if (!revision.equals("HEAD") && !ObjectId.isId(revision)) {
            throw new IllegalArgumentException("Use HEAD or the full commit ID.");
        }

        History history;
        // Never search parent directories. The selected folder must itself be a checkout.
        try (var repo = new FileRepositoryBuilder().setGitDir(folder.resolve(".git").toFile())
                .setWorkTree(folder.toFile()).setMustExist(true).build()) {
            ObjectId tip = repo.resolve(revision);
            if (tip == null) throw new IllegalArgumentException("No commit found at this revision.");
            history = GitHistory.read(repo, tip);
        }

        String name = root.toRealPath().relativize(folder).toString().replace('\\', '/');
        if (name.isEmpty()) name = ".";
        db.execute("lock table gi_meta in share row exclusive mode");
        db.update("delete from gi_meta");
        db.update("delete from gi_files");
        db.update("delete from gi_commits");
        db.batchUpdate("insert into gi_files(path) values(?)", history.files(), 500,
                (ps, path) -> ps.setString(1, path));
        List<Object[]> commits = new ArrayList<>();
        List<Object[]> paths = new ArrayList<>();
        for (var change : history.changes()) {
            var c = change.commit();
            commits.add(new Object[]{c.id(), Timestamp.from(c.committedAt()), c.subject(), commits.size()});
            for (String path : change.paths()) paths.add(new Object[]{c.id(), path});
        }
        db.batchUpdate("insert into gi_commits(id,committed_at,subject,position_in_history) values(?,?,?,?)", commits);
        db.batchUpdate("insert into gi_paths(commit_id,path) values(?,?)", paths);
        db.update("insert into gi_meta(repository,revision) values(?,?)", name, history.revision());
        return new ApiModels.ImportResponse(name, history.revision(), commits.size(), history.files().size());
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Map<String, Object> snapshot() {
        var meta = db.queryForList("select repository,revision,imported_at from gi_meta");
        return Map.of("meta", meta.isEmpty() ? Map.of() : meta.getFirst(),
                "files", db.queryForObject("select count(*) from gi_files", Integer.class),
                "commits", db.queryForObject("select count(*) from gi_commits", Integer.class));
    }

    public List<ApiModels.FileRow> files(String query) {
        return db.query("select path from gi_files where strpos(lower(path),lower(?)) > 0 order by path limit 200",
                (rs, n) -> new ApiModels.FileRow(rs.getString(1)), query.trim());
    }

    public List<ApiModels.CommitRow> commits(int offset, int limit) {
        return changes(offset, Math.clamp(limit, 1, 200)).stream()
                .map(c -> new ApiModels.CommitRow(c.commit().id(), c.commit().committedAt().toString(),
                        c.commit().subject(), c.paths().stream().sorted().toList())).toList();
    }

    // Preserve the CLI's first-parent order even if commit times tie or run backwards.
    private List<History.Change> changes(int offset, int limit) {
        return db.query("""
                select c.id, c.committed_at, c.subject, array_agg(p.path order by p.path) as paths
                from gi_commits c join gi_paths p on p.commit_id=c.id
                group by c.id, c.position_in_history
                order by c.position_in_history, c.committed_at desc, c.id
                limit ? offset ?
                """, (rs, n) -> new History.Change(new History.Commit(rs.getString(1),
                        rs.getTimestamp(2).toInstant(), rs.getString(3)),
                        Set.of((String[]) rs.getArray(4).getArray())), limit, Math.max(0, offset));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public ImpactReport impact(List<String> input) {
        if (input == null || input.isEmpty() || input.stream().anyMatch(p -> p == null || p.isBlank())) {
            throw new IllegalArgumentException("Select one or more indexed files.");
        }
        String revision = db.query("select revision from gi_meta",
                (rs, row) -> rs.getString(1)).stream().findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Import a repository before analyzing impact."));
        var files = new HashSet<>(db.queryForList("select path from gi_files", String.class));
        if (!files.containsAll(input)) {
            throw new IllegalArgumentException("Some files are missing from the current snapshot. Refresh the page.");
        }
        return engine.analyze(new History(revision, changes(0, Integer.MAX_VALUE), files), Set.copyOf(input));
    }
}
