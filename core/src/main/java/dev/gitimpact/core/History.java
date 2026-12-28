package dev.gitimpact.core;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** A revision's eligible changes in newest-first ancestry order and its file inventory. */
public record History(String revision, List<Change> changes, Set<String> files) {
    public History {
        changes = List.copyOf(changes);
        files = Set.copyOf(files);
    }

    public record Commit(String id, Instant committedAt, String subject) {}

    public record Change(Commit commit, Set<String> paths) {
        public Change {
            paths = Set.copyOf(paths);
        }
    }
}
