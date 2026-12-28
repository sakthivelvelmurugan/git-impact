package dev.gitimpact.core;

import dev.gitimpact.core.History.Change;
import dev.gitimpact.core.History.Commit;
import dev.gitimpact.core.ImpactReport.Outcome;
import dev.gitimpact.core.ImpactReport.Suggestion;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Stateless directional co-change scoring. Only count pairs involving the selected paths. */
public final class CoChangeEngine {
    public static final int MIN_SUPPORT = 2;
    public static final int MAX_SUGGESTIONS = 5;
    public static final int MAX_EVIDENCE = 3;

    private static final Comparator<Suggestion> RANK = Comparator
            .comparingDouble(Suggestion::frequency).reversed()
            .thenComparing(Comparator.comparingInt(Suggestion::together).reversed())
            .thenComparing(Suggestion::path)
            .thenComparing(Suggestion::triggeredBy);

    public ImpactReport analyze(History history, Set<String> selected) {
        return analyze(history, selected, Set.of());
    }

    /** Deleted paths cannot trigger a suggestion or appear as companions. */
    public ImpactReport analyze(History history, Set<String> selected, Set<String> deleted) {
        if (selected.isEmpty() && deleted.isEmpty()) {
            return empty(Outcome.NO_CHANGES);
        }
        Set<String> inputs = selected.stream()
                .filter(path -> !PathRules.ignored(path) && !deleted.contains(path))
                .collect(Collectors.toSet());
        if (inputs.isEmpty()) {
            return empty(Outcome.NO_ELIGIBLE_PATHS);
        }
        if (history.changes().isEmpty()) {
            return empty(Outcome.NO_HISTORY);
        }

        Map<String, Integer> observations = new HashMap<>();
        Map<Pair, Support> pairs = new HashMap<>();
        for (Change change : history.changes()) {
            for (String input : change.paths()) {
                if (!inputs.contains(input)) {
                    continue;
                }
                // Include solo edits in the denominator, even when no companion survives.
                observations.merge(input, 1, Integer::sum);
                for (String candidate : change.paths()) {
                    if (!selected.contains(candidate) && !deleted.contains(candidate)
                            && history.files().contains(candidate) && !PathRules.ignored(candidate)) {
                        pairs.computeIfAbsent(new Pair(input, candidate), k -> new Support())
                                .record(change.commit());
                    }
                }
            }
        }
        if (observations.values().stream().noneMatch(n -> n >= MIN_SUPPORT)) {
            return empty(Outcome.INSUFFICIENT_HISTORY);
        }

        Map<String, Suggestion> best = new HashMap<>();
        pairs.forEach((pair, support) -> {
            if (support.count >= MIN_SUPPORT) {
                Suggestion suggestion = new Suggestion(pair.candidate, pair.input, support.count,
                        observations.get(pair.input), PathRules.likelyTest(pair.candidate), support.evidence);
                best.merge(pair.candidate, suggestion, (a, b) -> RANK.compare(a, b) <= 0 ? a : b);
            }
        });
        if (best.isEmpty()) {
            return empty(Outcome.NO_MATCHES);
        }
        return new ImpactReport(Outcome.SUGGESTIONS,
                best.values().stream().sorted(RANK).limit(MAX_SUGGESTIONS).toList());
    }

    private static ImpactReport empty(Outcome outcome) {
        return new ImpactReport(outcome, List.of());
    }

    private record Pair(String input, String candidate) {}

    private static final class Support {
        int count;
        final List<Commit> evidence = new ArrayList<>(MAX_EVIDENCE);

        void record(Commit commit) {
            count++;
            if (count <= MAX_EVIDENCE) {
                evidence.add(commit);
            }
        }
    }
}
