package dev.gitimpact.cli;

import dev.gitimpact.core.HistoricalEvaluation;
import dev.gitimpact.core.HistoricalEvaluation.Metrics;
import dev.gitimpact.core.HistoricalEvaluation.Result;
import dev.gitimpact.git.GitHistory;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.ObjectId;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.Option;
import picocli.CommandLine.Spec;

import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.Callable;

@Command(name = "evaluate", mixinStandardHelpOptions = true, versionProvider = GitImpact.Version.class,
        description = "Test co-change recommendations against training-file popularity on later commits.")
final class Evaluate implements Callable<Integer> {
    @Spec CommandSpec spec;

    @Option(names = {"-r", "--repo"}, defaultValue = ".", paramLabel = "DIR",
            description = "Root of a local checkout or bare repository.")
    Path directory;

    @Option(names = "--revision", defaultValue = Constants.HEAD, paramLabel = "SHA",
            description = "Full commit ID to evaluate through (default: HEAD).")
    String revision;

    @Option(names = "--csv", description = "Write one CSV row with headers and scores in [0,1].")
    boolean csv;

    @Override
    public Integer call() {
        try (var git = Git.open(directory.toRealPath().toFile())) {
            var repository = git.getRepository();
            if (!Constants.HEAD.equals(revision) && !ObjectId.isId(revision)) {
                throw new IllegalArgumentException("Use a full commit ID or HEAD.");
            }
            ObjectId tip = repository.resolve(revision);
            if (tip == null) {
                throw new IllegalArgumentException("No commit at the requested revision.");
            }
            var sample = new HistoricalEvaluation(GitHistory.read(repository, tip).changes());
            var files = GitHistory.filesAt(repository, ObjectId.fromString(sample.cutoff()));
            Result result = sample.evaluate(files);
            PrintWriter out = spec.commandLine().getOut();
            if (csv) {
                printCsv(out, tip.name(), result);
            } else {
                out.printf("Revision %s%nTraining cutoff %s%n", tip.name(), result.cutoff());
                out.printf("Training %d | Held out %d | Multi-file %d | Trials %d%n%n",
                        result.trainingCommits(), result.heldOutCommits(), result.evaluatedCommits(), result.trials());
                out.printf("%-16s %10s %10s %10s%n", "Method", "Hit@5", "Recall@5", "Coverage");
                printMetrics(out, "GitImpact", result.coChange());
                printMetrics(out, "Popularity", result.popularity());
                out.println("Commit-weighted results measure co-edits. They cannot prove a change was needed.");
            }
            out.flush();
            return CommandLine.ExitCode.OK;
        } catch (IllegalArgumentException e) {
            spec.commandLine().getErr().println("Cannot evaluate: " + GitImpact.safe(e.getMessage()));
            return CommandLine.ExitCode.USAGE;
        } catch (IOException | RuntimeException e) {
            spec.commandLine().getErr().println("Repository error: " + GitImpact.safe(e.getMessage()));
            return CommandLine.ExitCode.SOFTWARE;
        }
    }

    private static void printMetrics(PrintWriter out, String method, Metrics metrics) {
        out.printf(Locale.ROOT, "%-16s %9.2f%% %9.2f%% %9.2f%%%n", method,
                100 * metrics.hitAt5(), 100 * metrics.recallAt5(), 100 * metrics.coverage());
    }

    private static void printCsv(PrintWriter out, String tip, Result result) {
        out.println("revision,cutoff,training,held_out,evaluated,trials,hit_at_5,recall_at_5,coverage,"
                + "popularity_hit_at_5,popularity_recall_at_5,popularity_coverage");
        Metrics model = result.coChange();
        Metrics baseline = result.popularity();
        out.printf(Locale.ROOT, "%s,%s,%d,%d,%d,%d,%.8f,%.8f,%.8f,%.8f,%.8f,%.8f%n",
                tip, result.cutoff(), result.trainingCommits(), result.heldOutCommits(),
                result.evaluatedCommits(), result.trials(), model.hitAt5(), model.recallAt5(),
                model.coverage(), baseline.hitAt5(), baseline.recallAt5(), baseline.coverage());
    }
}
