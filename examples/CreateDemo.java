import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.PersonIdent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneOffset;

/** Creates a fresh, isolated example checkout and prints its path for use with --repo. */
public class CreateDemo {
    private static final String CONTROLLER = "UserController.java";
    private static final String SERVICE = "UserService.java";
    private static final String TEST = "UserControllerTest.java";

    public static void main(String[] args) throws Exception {
        if (args.length > 1) {
            throw new IllegalArgumentException("Expected zero arguments or a new directory name.");
        }
        // Refuse to initialize an existing directory, even if it appears empty.
        Path repo = args.length == 0 ? Files.createTempDirectory("gitimpact-demo-")
                : Files.createDirectory(Path.of(args[0]).toAbsolutePath());
        try (Git git = Git.init().setDirectory(repo.toFile()).setInitialBranch("main").call()) {
            var config = git.getRepository().getConfig();
            config.setBoolean("core", null, "autocrlf", false);
            config.setString("core", null, "hooksPath", ".git/no-hooks");
            config.save();

            commit(git, 1, "Start example", "README.md");
            commit(git, 2, "Add user lookup", CONTROLLER, SERVICE, TEST);
            commit(git, 3, "Handle a missing user", CONTROLLER, SERVICE, TEST);
            commit(git, 4, "Add user preferences", CONTROLLER, SERVICE, "Preferences.java");
            commit(git, 5, "Validate user IDs", CONTROLLER, SERVICE, TEST);
            commit(git, 6, "Clarify HTTP response", CONTROLLER);

            // The unstaged service edit must not suppress its recommendation.
            Files.writeString(repo.resolve(CONTROLLER), "// staged edit\n");
            git.add().addFilepattern(CONTROLLER).call();
            Files.writeString(repo.resolve(SERVICE), "// unstaged edit\n");
        }
        System.out.println(repo);
    }

    private static void commit(Git git, int day, String message, String... paths) throws Exception {
        var when = LocalDate.of(2026, 12, day).atStartOfDay().toInstant(ZoneOffset.UTC);
        var author = new PersonIdent("GitImpact Demo", "demo@example.org", when, ZoneOffset.UTC);
        for (String path : paths) {
            Files.writeString(git.getRepository().getWorkTree().toPath().resolve(path),
                    "// " + message + "\n");
        }
        git.add().addFilepattern(".").call();
        git.commit().setAuthor(author).setCommitter(author).setMessage(message)
                .setSign(false).setNoVerify(true).call();
    }
}
