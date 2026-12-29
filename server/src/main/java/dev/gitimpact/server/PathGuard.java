package dev.gitimpact.server;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

final class PathGuard {
    private PathGuard() {}

    static Path resolve(Path root, Path requested) {
        try {
            Path realRoot = root.toRealPath();
            Path candidate = root.resolve(requested).toRealPath();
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
        return !Files.isSymbolicLink(path) && !Files.isSymbolicLink(git)
                && Files.isDirectory(git) && Files.isRegularFile(git.resolve("HEAD"))
                && !Files.isSymbolicLink(git.resolve("objects"))
                && !Files.exists(git.resolve("objects/info/alternates"));
    }
}
