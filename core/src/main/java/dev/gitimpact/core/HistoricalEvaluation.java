package dev.gitimpact.core;

import dev.gitimpact.core.History.Change;
import dev.gitimpact.core.ImpactReport.Suggestion;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Set;

/** A frozen chronological split. Only the training tree may supply available companions. */
public final class HistoricalEvaluation {
    private final List<Change> training;
    private final List<Change> heldOut;

    public HistoricalEvaluation(List<Change> newestFirst) {
        int trainSize = newestFirst.size() * 4 / 5;
        if (trainSize == 0) {
            throw new IllegalArgumentException("Insufficient eligible history for a chronological split.");
        }
        int cut = newestFirst.size() - trainSize;
        training = List.copyOf(newestFirst.subList(cut, newestFirst.size()));
        heldOut = List.copyOf(newestFirst.subList(0, cut));
    }

    public String cutoff() {
        return training.getFirst().commit().id();
    }

    public record Metrics(double hitAt5, double recallAt5, double coverage) {}

    public record Result(String cutoff, int trainingCommits, int heldOutCommits,
                         int evaluatedCommits, int trials, Metrics coChange, Metrics popularity) {}

    public Result evaluate(Set<String> filesAtCutoff) {
        var history = new History(cutoff(), training, filesAtCutoff);
        var engine = new CoChangeEngine();
        var popularity = popularFiles(history);
        var coChange = new Totals();
        var baseline = new Totals();
        int evaluated = 0;
        int trials = 0;
        for (Change change : heldOut) {
            Set<String> actual = change.paths();
            if (actual.size() < 2) {
                continue;
            }
            evaluated++;
            for (String input : actual) {
                trials++;
                List<String> predictions = engine.analyze(history, Set.of(input)).suggestions()
                        .stream().map(Suggestion::path).toList();
                List<String> control = popularity.stream().filter(p -> !p.equals(input))
                        .limit(CoChangeEngine.MAX_SUGGESTIONS).toList();
                coChange.add(actual, predictions);
                baseline.add(actual, control);
            }
        }
        if (evaluated == 0) {
            throw new IllegalArgumentException("No multi-file changes in the held-out period.");
        }
        return new Result(cutoff(), training.size(), heldOut.size(), evaluated, trials,
                coChange.mean(evaluated), baseline.mean(evaluated));
    }

    private static List<String> popularFiles(History history) {
        var counts = new HashMap<String, Integer>();
        for (Change change : history.changes()) {
            for (String path : change.paths()) {
                if (history.files().contains(path)) {
                    counts.merge(path, 1, Integer::sum);
                }
            }
        }
        return counts.keySet().stream()
                .sorted(Comparator.<String>comparingInt(counts::get).reversed()
                        .thenComparing(Comparator.naturalOrder()))
                .toList();
    }

    private static final class Totals {
        private double hits;
        private double recall;
        private double coverage;

        void add(Set<String> actual, List<String> suggestions) {
            // All inputs of a single commit together carry weight one, including abstentions.
            double weight = 1.0 / actual.size();
            long found = suggestions.stream().filter(actual::contains).count();
            if (found > 0) {
                hits += weight;
            }
            recall += weight * found / (actual.size() - 1);
            if (!suggestions.isEmpty()) {
                coverage += weight;
            }
        }

        Metrics mean(int commits) {
            return new Metrics(hits / commits, recall / commits, coverage / commits);
        }
    }
}
