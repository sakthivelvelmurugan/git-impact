package dev.gitimpact.core;

import java.util.List;

public record ImpactReport(Outcome outcome, List<Suggestion> suggestions) {
    public ImpactReport {
        suggestions = List.copyOf(suggestions);
    }

    public enum Outcome {
        NO_CHANGES, NO_ELIGIBLE_PATHS, NO_HISTORY, INSUFFICIENT_HISTORY, NO_MATCHES, SUGGESTIONS
    }

    public record Suggestion(String path, String triggeredBy, int together, int observations,
                             boolean likelyTest, List<History.Commit> evidence) {
        public Suggestion {
            evidence = List.copyOf(evidence);
        }

        public double frequency() {
            return (double) together / observations;
        }
    }
}
