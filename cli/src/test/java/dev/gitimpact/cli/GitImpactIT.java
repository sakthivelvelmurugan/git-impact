package dev.gitimpact.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/** Black-box checks against the actual shaded JAR and independently staged native Git edits. */
class GitImpactIT {
    private static final String JAVA = Path.of(System.getProperty("java.home"), "bin", "java").toString();
    private static final String JAR = Path.of("target/gitimpact.jar").toAbsolutePath().toString();
    private static final String DEMO = Path.of("../examples/CreateDemo.java").toAbsolutePath().toString();
    private static final String HEAD = "7a03d6ef00a316e870d42a6caf102a190abb29f2";

    @TempDir Path temp;

    @Test
    void stagedOnlyWithEvidenceAndReadOnlyState() throws Exception {
        String demo = run(temp, 0, JAVA, "-Djava.io.tmpdir=" + temp, "-cp", JAR, DEMO);
        Path repo = Path.of(demo.strip());
        assertEquals(HEAD, git(repo, "rev-parse", "HEAD").strip());
        String status = git(repo, "status", "--porcelain");
        assertTrue(status.contains("M  UserController.java"));
        assertTrue(status.contains(" M UserService.java"));

        String output = checkWithoutMutation(repo);
        assertTrue(output.contains("1. UserService.java"), output);
        assertTrue(output.contains("UserController.java in 4/5 commits (80%)"), output);
        assertTrue(output.contains("2. UserControllerTest.java [likely test]"), output);
        assertTrue(output.contains("UserController.java in 3/5 commits (60%)"), output);
        assertTrue(output.contains("d557d25b2f69  2026-12-05  Validate user IDs"), output);
        assertFalse(output.contains("Preferences.java"), output);
        assertTrue(output.contains("Advisory only"), output);

        git(repo, "add", "UserService.java");
        String both = checkWithoutMutation(repo);
        assertFalse(both.contains(". UserService.java"), both);
        assertTrue(both.contains("1. UserControllerTest.java"), both);
        assertTrue(both.contains("UserService.java in 3/4 commits (75%)"), both);

        // A staged removal also excludes the file, but cannot trigger recommendations.
        git(repo, "rm", "--cached", "-f", "UserService.java");
        String removed = checkWithoutMutation(repo);
        assertFalse(removed.contains("UserService.java"), removed);
        assertTrue(removed.contains("UserController.java in 3/5 commits (60%)"), removed);

        git(repo, "restore", "--staged", "UserController.java");
        assertTrue(checkWithoutMutation(repo).contains("Only deletions or ignored paths"));
        git(repo, "restore", "--staged", "UserService.java");
        assertTrue(checkWithoutMutation(repo).contains("No staged changes"));
    }

    @Test
    void prUsesTheCommonAncestorAndExcludesDeletedFiles() throws Exception {
        Path repo = Path.of(run(temp, 0, JAVA, "-Djava.io.tmpdir=" + temp, "-cp", JAR, DEMO).strip());
        git(repo, "config", "user.name", "Demo");
        git(repo, "config", "user.email", "demo@example.org");
        git(repo, "switch", "-c", "feature");
        git(repo, "commit", "--no-gpg-sign", "-m", "PR change");
        git(repo, "switch", "main");
        Files.writeString(repo.resolve("UserController.java"), "base edit");
        git(repo, "commit", "--no-gpg-sign", "-am", "Base changed after branching");

        String before = state(repo);
        String report = run(repo, 0, JAVA, "-jar", JAR, "pr", "--base", "main", "--head", "feature");
        assertEquals(before, state(repo));
        assertTrue(report.contains("History cutoff: " + HEAD.substring(0, 12)), report);
        assertTrue(report.contains("UserController.java in 4/5 commits"), report);
        assertTrue(report.contains("UserController.java in 3/5 commits"), report);
        assertFalse(report.contains("Staged changes"), report);

        git(repo, "switch", "feature");
        git(repo, "rm", "UserService.java");
        git(repo, "commit", "--no-gpg-sign", "-m", "Remove service");
        String removed = run(repo, 0, JAVA, "-jar", JAR, "pr", "--base", "main");
        assertFalse(removed.contains("UserService.java"), removed);
        assertTrue(removed.contains("UserControllerTest.java"), removed);
        assertTrue(run(repo, 2, JAVA, "-jar", JAR, "pr", "--base", "missing").contains("Invalid PR input"));
    }

    @Test
    void evaluatesAPinnedRevisionWithoutIncludingLaterEdits() throws Exception {
        Path repo = Path.of(run(temp, 0, JAVA, "-Djava.io.tmpdir=" + temp, "-cp", JAR, DEMO).strip());
        String tip = git(repo, "rev-parse", "HEAD~1").strip();
        String cutoff = git(repo, "rev-parse", "HEAD~2").strip();
        String csv = run(repo, 0, JAVA, "-jar", JAR, "evaluate", "--revision", tip, "--csv");
        assertEquals(2, csv.lines().count());
        assertTrue(csv.contains(tip + "," + cutoff + ",3,1,1,3,1.00000000,"), csv);
        assertTrue(run(repo, 2, JAVA, "-jar", JAR, "evaluate").contains("No multi-file"));
        assertTrue(run(repo, 2, JAVA, "-jar", JAR, "evaluate", "--revision", "invalid")
                .contains("full commit ID"));
    }

    @Test
    void distinguishesNewUntrackedIntentToAddAndFirstStagedFile() throws Exception {
        Path repo = Files.createDirectory(temp.resolve("new checkout"));
        git(repo, "init", "-q");
        Files.writeString(repo.resolve("new.txt"), "hello");
        assertTrue(run(repo, 0, JAVA, "-jar", JAR, "check").contains("No staged changes"));
        git(repo, "add", "-N", "new.txt");
        assertTrue(checkWithoutMutation(repo).contains("No staged changes"));
        git(repo, "add", "new.txt");
        assertTrue(checkWithoutMutation(repo).contains("No eligible history"));
    }

    @Test
    void separatesUsageAndRepositoryFailures() throws Exception {
        assertTrue(run(temp, 2, JAVA, "-jar", JAR, "check", "--repo", "missing")
                .contains("Invalid input"));
        assertTrue(run(temp, 2, JAVA, "-jar", JAR, "check", "--unknown")
                .contains("Unknown option"));
        git(temp, "init", "-q");
        Files.writeString(temp.resolve(".git/index"), "corrupt index for testing");
        String failure = run(temp, 1, JAVA, "-jar", JAR, "check");
        assertTrue(failure.contains("Cannot check repository"), failure);
        assertFalse(failure.contains("Exception in thread"), failure);
    }

    private String checkWithoutMutation(Path repo) throws Exception {
        Path index = repo.resolve(".git/index");
        String before = state(repo);
        // Snapshot immediately around the JAR. Git diff can refresh the index itself.
        byte[] original = Files.readAllBytes(index);
        String result = run(temp, 0, JAVA, "-jar", JAR, "check", "--repo", repo.toString());
        assertArrayEquals(original, Files.readAllBytes(index));
        assertFalse(Files.exists(repo.resolve(".git/index.lock")));
        assertEquals(before, state(repo));
        return result;
    }

    private String state(Path repo) throws Exception {
        return git(repo, "status", "--porcelain=v2", "--branch")
                + git(repo, "diff", "--no-ext-diff", "--binary")
                + git(repo, "diff", "--cached", "--no-ext-diff", "--binary");
    }

    private String git(Path repo, String... args) throws Exception {
        var command = new ArrayList<>(List.of("git", "--no-optional-locks", "-c", "core.autocrlf=false",
                "-c", "core.hooksPath=.git/no-hooks", "-c", "color.ui=false",
                "-c", "diff.autoRefreshIndex=false"));
        command.addAll(List.of(args));
        return run(repo, 0, command.toArray(String[]::new));
    }

    private String run(Path cwd, int expectedExit, String... args) throws Exception {
        Path log = Files.createTempFile(temp, "process-", ".log");
        try {
            ProcessBuilder builder = new ProcessBuilder(args).directory(cwd.toFile())
                    .redirectErrorStream(true).redirectOutput(log.toFile());
            // A caller may be running Maven from a hook. Only use the temporary repository.
            builder.environment().keySet().removeIf(key -> key.startsWith("GIT_"));
            Process process = builder.start();
            if (!process.waitFor(60, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                throw new IOException("Timed out running " + args[0]);
            }
            String output = Files.readString(log, StandardCharsets.UTF_8);
            assertEquals(expectedExit, process.exitValue(), output);
            return output;
        } finally {
            Files.deleteIfExists(log);
        }
    }
}
