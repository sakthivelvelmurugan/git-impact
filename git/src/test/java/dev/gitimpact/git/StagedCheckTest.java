package dev.gitimpact.git;

import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.dircache.DirCacheEntry;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.FileMode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class StagedCheckTest {
    @TempDir Path directory;

    @Test
    void rejectsBareRepositories() throws Exception {
        try (Git ignored = Git.init().setBare(true).setDirectory(directory.toFile()).call()) {
            assertThrows(IllegalArgumentException.class, () -> StagedCheck.run(directory));
        }
    }

    @Test
    void reportsUnmergedIndexWithoutResolvingIt() throws Exception {
        try (Git git = Git.init().setDirectory(directory.toFile()).call()) {
            var repo = git.getRepository();
            try (var objects = repo.newObjectInserter()) {
                var index = repo.lockDirCache();
                try {
                    var builder = index.builder();
                    for (int stage = 1; stage <= 3; stage++) {
                        var entry = new DirCacheEntry("file", stage);
                        entry.setFileMode(FileMode.REGULAR_FILE);
                        entry.setObjectId(objects.insert(Constants.OBJ_BLOB, new byte[]{(byte) stage}));
                        builder.add(entry);
                    }
                    objects.flush();
                    assertTrue(builder.commit());
                } finally {
                    index.unlock();
                }
            }

            Path indexPath = repo.getIndexFile().toPath();
            byte[] before = Files.readAllBytes(indexPath);
            IOException error = assertThrows(IOException.class, () -> StagedCheck.run(directory));
            assertTrue(error.getMessage().contains("conflicts"));
            assertArrayEquals(before, Files.readAllBytes(indexPath));
        }
    }
}
