package dev.gitimpact.core;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Shared rules for repository-relative Git paths (forward slashes, case-sensitive). */
public final class PathRules {
    public static final int MAX_COMMITS = 1_000;
    public static final int MAX_TOUCHED_PATHS = 50;

    private static final Set<String> LOCKFILES = Set.of(
            "package-lock.json", "npm-shrinkwrap.json", "yarn.lock", "pnpm-lock.yaml",
            "bun.lock", "bun.lockb", "Cargo.lock", "poetry.lock", "Pipfile.lock",
            "Gemfile.lock", "composer.lock", "gradle.lockfile");
    private static final Pattern GENERATED = Pattern.compile(
            "(^|/)(target|node_modules|dist|build|coverage|\\.gradle|__pycache__)/");
    private static final Pattern TEST_DIR = Pattern.compile("(^|/)(test|tests|__tests__)/");

    private PathRules() {}

    public static boolean ignored(String path) {
        return GENERATED.matcher(path).find() || LOCKFILES.contains(filename(path));
    }

    public static boolean likelyTest(String path) {
        String name = filename(path);
        String lower = name.toLowerCase(Locale.ROOT);
        return TEST_DIR.matcher(path).find() || name.matches(".*(Test|Tests|Spec|IT)\\.[^.]+")
                || lower.startsWith("test_") || lower.contains(".test.") || lower.contains(".spec.")
                || lower.endsWith("_test.go") || lower.endsWith("_test.py");
    }

    private static String filename(String path) {
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
