package dev.gitimpact.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

class PathGuardTest {
    @TempDir Path temp;

    @Test
    void rejectsEscapesAndResolvesRelativeCheckoutsWithinRoot() throws IOException {
        Path root = Files.createDirectory(temp.resolve("root"));
        Path checkout = Files.createDirectory(root.resolve("repo"));
        Path outside = Files.createDirectory(temp.resolve("outside"));
        assertEquals(checkout.toRealPath(), PathGuard.resolve(root, Path.of("repo")));
        assertThrows(IllegalArgumentException.class, () -> PathGuard.resolve(root, Path.of("../outside")));
        assertThrows(IllegalArgumentException.class, () -> PathGuard.resolve(root, outside));
        assertThrows(IllegalArgumentException.class, () -> PathGuard.resolve(root, Path.of("missing")));
    }

    @Test
    void rejectsGitFilesAndObjectAlternates() throws IOException {
        Path checkout = Files.createDirectory(temp.resolve("checkout"));
        Path linked = Files.createDirectory(temp.resolve("worktree"));
        Files.writeString(linked.resolve(".git"), "gitdir: ../checkout/.git");
        assertFalse(PathGuard.isCheckout(linked));
        Path info = Files.createDirectories(checkout.resolve(".git/objects/info"));
        Files.writeString(checkout.resolve(".git/HEAD"), "ref: refs/heads/main");
        assertTrue(PathGuard.isCheckout(checkout));
        Files.writeString(info.resolve("alternates"), "/outside/objects");
        assertFalse(PathGuard.isCheckout(checkout));
    }

    @Test
    void rejectsSymlinkEscapesWhenSupported() throws IOException {
        Path root = Files.createDirectory(temp.resolve("root"));
        Path outside = Files.createDirectory(temp.resolve("outside"));
        try {
            Files.createSymbolicLink(root.resolve("linked"), outside);
        } catch (UnsupportedOperationException | IOException e) {
            assumeTrue(false, "Symbolic links unavailable on this machine: " + e.getMessage());
        }
        assertThrows(IllegalArgumentException.class, () -> PathGuard.resolve(root, Path.of("linked")));
    }
}
