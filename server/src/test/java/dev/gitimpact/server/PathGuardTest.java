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
        assertEquals(root.toRealPath(), PathGuard.resolve(root, Path.of(".")));
        assertThrows(IllegalArgumentException.class, () -> PathGuard.resolve(root, checkout.toAbsolutePath()));
        assertThrows(IllegalArgumentException.class, () -> PathGuard.resolve(root, Path.of("repo/../../outside")));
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
    void rejectsDirectoriesWithoutLocalGitObjects() throws IOException {
        Path folder = Files.createDirectory(temp.resolve("incomplete"));
        Path git = Files.createDirectory(folder.resolve(".git"));
        Files.writeString(git.resolve("HEAD"), "ref: refs/heads/main");
        assertFalse(PathGuard.isCheckout(folder));
    }

    @Test
    void rejectsDirectoryLinkEscapesInDiscoveryAndImport() throws Exception {
        Path root = Files.createDirectory(temp.resolve("root"));
        Path outside = Files.createDirectory(temp.resolve("outside"));
        Files.createDirectories(outside.resolve(".git/objects"));
        Files.writeString(outside.resolve(".git/HEAD"), "ref: refs/heads/main");
        assertTrue(PathGuard.isCheckout(outside));
        Path link = root.resolve("linked");
        try {
            Files.createSymbolicLink(link, outside);
        } catch (UnsupportedOperationException | IOException e) {
            // Standard Windows accounts may create directory junctions without symlink privileges.
            assumeTrue(System.getProperty("os.name").startsWith("Windows"), e.getMessage());
            var builder = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden",
                    "-Command", "$ErrorActionPreference='Stop'; $target = Get-Item -LiteralPath ../outside; "
                    + "New-Item -ItemType Junction -Path linked -Target $target.FullName | Out-Null")
                    .directory(root.toFile()).redirectErrorStream(true);
            var process = builder.start();
            assertEquals(0, process.waitFor(), new String(process.getInputStream().readAllBytes()));
        }
        try {
            assertFalse(PathGuard.isCheckout(link));
            assertThrows(IllegalArgumentException.class, () -> PathGuard.resolve(root, Path.of("linked")));
        } finally {
            Files.deleteIfExists(link);
        }
    }
}
