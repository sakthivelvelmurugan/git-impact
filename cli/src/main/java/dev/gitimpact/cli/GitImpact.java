package dev.gitimpact.cli;

import dev.gitimpact.core.CoChangeEngine;
import dev.gitimpact.core.History.Commit;
import dev.gitimpact.core.ImpactReport;
import dev.gitimpact.core.ImpactReport.Suggestion;
import dev.gitimpact.git.StagedCheck;
import dev.gitimpact.git.GitHistory;
import org.eclipse.jgit.lib.ObjectId;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import java.nio.file.Files;
import java.util.Set;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;
import picocli.CommandLine.Model.CommandSpec;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.concurrent.Callable;
import java.util.regex.Pattern;

@Command(name = "gitimpact", mixinStandardHelpOptions = true,
        versionProvider = GitImpact.Version.class,
        description = "Find files worth reviewing based on how they changed together.",
        subcommands = {GitImpact.Check.class, GitImpact.Pr.class, Evaluate.class})
public final class GitImpact implements Runnable {
    private static final Pattern UNSAFE = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Zl}\\p{Zp}]");
    @Spec CommandSpec spec;

    public static void main(String[] args) {
        System.exit(new CommandLine(new GitImpact()).execute(args));
    }

    @Override
    public void run() {
        spec.commandLine().usage(spec.commandLine().getOut());
    }

    static final class Version implements CommandLine.IVersionProvider {
        @Override
        public String[] getVersion() {
            String version = GitImpact.class.getPackage().getImplementationVersion();
            return new String[] {"GitImpact " + (version == null ? "development" : version)};
        }
    }

    @Command(name = "check", mixinStandardHelpOptions = true, versionProvider = Version.class,
            description = "Review staged additions and modifications against local Git history.",
            footer = "Exit codes: 0 completed (advisory), 1 repository error, 2 invalid input.")
    static final class Check implements Callable<Integer> {
        @Spec CommandSpec spec;

        @Option(names = {"-r", "--repo"}, defaultValue = ".", paramLabel = "DIR",
                description = "Directory inside the working tree (default: current directory).")
        Path directory;

        @Override
        public Integer call() {
            try {
                print(StagedCheck.run(directory), spec.commandLine().getOut());
                return CommandLine.ExitCode.OK;
            } catch (IllegalArgumentException e) {
                spec.commandLine().getErr().println("Invalid input: " + safe(e.getMessage()));
                return CommandLine.ExitCode.USAGE;
            } catch (IOException | RuntimeException e) {
                spec.commandLine().getErr().println("Cannot check repository: " + safe(e.getMessage()));
                return CommandLine.ExitCode.SOFTWARE;
            }
        }
    }


    @Command(name = "pr", mixinStandardHelpOptions = true, versionProvider = Version.class,
            description = "Review a PR diff using history cut off at the supplied base revision.")
    static final class Pr implements Callable<Integer> {
        @Spec CommandSpec spec;
        @Option(names = {"-r", "--repo"}, defaultValue = ".", paramLabel = "DIR") Path directory;
        @Option(names = "--base", required = true, paramLabel = "REVISION") String base;
        @Option(names = "--head", defaultValue = "HEAD", paramLabel = "REVISION") String head;
        @Option(names = "--paths-file", required = true, paramLabel = "FILE") Path pathsFile;

        @Override public Integer call() {
            try (Repository repository = new FileRepositoryBuilder().findGitDir(directory.toFile()).build()) {
                ObjectId baseId = repository.resolve(base);
                ObjectId headId = repository.resolve(head);
                if (baseId == null || headId == null) throw new IllegalArgumentException("base or head revision could not be resolved");
                Set<String> paths = Set.copyOf(Files.readAllLines(pathsFile).stream().filter(s -> !s.isBlank()).map(String::trim).toList());
                ImpactReport report = new CoChangeEngine().analyze(GitHistory.read(repository, baseId), paths);
                PrintWriter out = spec.commandLine().getOut();
                out.println("GitImpact | PR advisory");
                out.println("History cutoff: " + baseId.name().substring(0, 12) + " | Head: " + headId.name().substring(0, 12));
                print(report, out);
                return CommandLine.ExitCode.OK;
            } catch (IllegalArgumentException e) {
                spec.commandLine().getErr().println("Invalid PR input: " + safe(e.getMessage()));
                return CommandLine.ExitCode.USAGE;
            } catch (IOException | RuntimeException e) {
                spec.commandLine().getErr().println("Cannot analyze PR: " + safe(e.getMessage()));
                return CommandLine.ExitCode.SOFTWARE;
            }
        }
    }

    static void print(ImpactReport report, PrintWriter out) {
        out.println("GitImpact | Staged changes");
        switch (report.outcome()) {
            case NO_CHANGES -> out.println("No staged changes. Stage files with git add to check them.");
            case NO_ELIGIBLE_PATHS -> out.println("Only deletions or ignored paths are staged.");
            case NO_HISTORY -> out.println("No eligible history yet. GitImpact needs prior commits.");
            case INSUFFICIENT_HISTORY -> out.printf(
                    "Insufficient history. No staged input has %d eligible past changes.%n",
                    CoChangeEngine.MIN_SUPPORT);
            case NO_MATCHES -> out.printf(
                    "No eligible file outside the staged changes meets the %d-commit minimum.%n",
                    CoChangeEngine.MIN_SUPPORT);
            case SUGGESTIONS -> {
                int rank = 1;
                for (Suggestion suggestion : report.suggestions()) {
                    out.printf("%n%d. %s%s%n", rank++, safe(suggestion.path()),
                            suggestion.likelyTest() ? " [likely test]" : "");
                    out.printf("   Changed with %s in %d/%d commits (%s)%n",
                            safe(suggestion.triggeredBy()), suggestion.together(),
                            suggestion.observations(), percent(suggestion));
                    for (Commit commit : suggestion.evidence()) {
                        out.printf("   %s  %s  %s%n", commit.id().substring(0, 12),
                                commit.committedAt().atOffset(ZoneOffset.UTC).toLocalDate(),
                                safe(commit.subject()));
                    }
                }
            }
        }
        out.println();
        out.println("Advisory only. History cannot tell which changes are required.");
        out.flush();
    }

    private static String percent(Suggestion suggestion) {
        double value = 100 * suggestion.frequency();
        String format = (suggestion.together() * 100) % suggestion.observations() == 0
                ? "%.0f%%" : "%.1f%%";
        return String.format(Locale.ROOT, format, value);
    }

    // Git paths and commit subjects may include newlines or terminal escape sequences.
    static String safe(String value) {
        return value == null ? "Unknown error" : UNSAFE.matcher(value).replaceAll("?");
    }
}
