package dev.gitimpact.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class PathGuard {
    private PathGuard() {}

    static Path resolve(Path root, Path requested) {
        // Reject drive-qualified, UNC and escaping paths before accessing the filesystem.
        if (requested.getRoot() != null || requested.normalize().startsWith("..")) {
            throw new IllegalArgumentException("Use a relative directory inside the configured import root.");
        }
        try {
            Path realRoot = root.toRealPath();
            Path candidate = realRoot.resolve(requested.normalize()).toRealPath();
            if (!candidate.startsWith(realRoot) || !Files.isDirectory(candidate)) {
                throw new IllegalArgumentException("Choose a directory inside the configured import root.");
            }
            return candidate;
        } catch (IOException e) {
            throw new IllegalArgumentException("Directory not found under the configured import root.");
        }
    }

    static boolean isCheckout(Path path) {
        Path git = path.resolve(".git");
        try {
            // A Windows directory junction can be a reparse point without being a symbolic link.
            Path folder = path.toAbsolutePath().normalize();
            Path actual = folder.toRealPath();
            if (folder.getParent() != null &&
                    !actual.equals(folder.getParent().toRealPath().resolve(folder.getFileName()))) {
                return false;
            }
            Path expected = actual.resolve(".git");
            return Files.isDirectory(git) && git.toRealPath().equals(expected)
                    && git.resolve("objects").toRealPath().equals(expected.resolve("objects"))
                    && git.resolve("HEAD").toRealPath().equals(expected.resolve("HEAD"))
                    && Files.isRegularFile(git.resolve("HEAD"))
                    && !Files.exists(git.resolve("objects/info/alternates"));
        } catch (IOException e) {
            return false;
        }
    }
}
