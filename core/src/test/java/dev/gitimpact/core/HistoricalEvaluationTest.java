package dev.gitimpact.core;

import dev.gitimpact.core.History.Change;
import dev.gitimpact.core.History.Commit;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class HistoricalEvaluationTest {
    private static final double EPSILON = 1e-10;

    @Test
    void weightsCommitsEquallyAndCountsAbstentionsAgainstBothMetrics() {
        // A and B predict one another. Neither C nor Z exists at the training cutoff.
        var sample = sample("A B C", "A Z", "A B", "A B", "B", "B", "A", "A", "B", "B");
        assertEquals("2", sample.cutoff());
        var result = sample.evaluate(Set.of("A", "B"));
        assertEquals(8, result.trainingCommits());
        assertEquals(2, result.heldOutCommits());
        assertEquals(2, result.evaluatedCommits());
        assertEquals(5, result.trials());
        assertEquals(1.0 / 3, result.coChange().hitAt5(), EPSILON);
        assertEquals(1.0 / 6, result.coChange().recallAt5(), EPSILON);
        assertEquals(7.0 / 12, result.coChange().coverage(), EPSILON);
        assertEquals(0.75, result.popularity().hitAt5(), EPSILON);
        assertEquals(7.0 / 12, result.popularity().recallAt5(), EPSILON);
        assertEquals(1.0, result.popularity().coverage(), EPSILON);
    }

    @Test
    void earlierHeldOutChangesNeverBecomeEvidenceForLaterTrials() {
        var sample = sample("X Y", "X Y", "X Y", "X", "Y", "X");
        // Only one joint observation in training. Including either held-out change would qualify it.
        var result = sample.evaluate(Set.of("X", "Y"));
        assertEquals(4, result.trainingCommits());
        assertEquals(0.0, result.coChange().coverage());
        assertEquals(1.0, result.popularity().hitAt5());
    }

    @Test
    void cutoffInventoryAppliesToBothRankingsAndSoloTestCommitsAreExcluded() {
        var result = sample("solo", "A B", "A B", "A B", "A", "A").evaluate(Set.of("A"));
        assertEquals(2, result.heldOutCommits());
        assertEquals(1, result.evaluatedCommits());
        assertEquals(2, result.trials());
        assertEquals(0.5, result.popularity().hitAt5());
        assertEquals(0.5, result.coChange().hitAt5());
    }

    @Test
    void neitherRankingCanUseMoreThanFivePredictions() {
        String all = "A B C D E F G";
        var result = sample(all, all, all, "A", "B").evaluate(Set.of(all.split(" ")));
        assertEquals(5.0 / 6, result.popularity().recallAt5(), EPSILON);
        assertEquals(5.0 / 6, result.coChange().recallAt5(), EPSILON);
    }

    @Test
    void refusesMissingTrainingDataAndEmptyTestSets() {
        assertThrows(IllegalArgumentException.class, () -> sample("A B"));
        var sample = sample("A", "A B", "A B", "A B", "A");
        assertThrows(IllegalArgumentException.class, () -> sample.evaluate(Set.of("A", "B")));
    }

    private static HistoricalEvaluation sample(String... newestFirst) {
        List<Change> changes = IntStream.range(0, newestFirst.length)
                .mapToObj(i -> new Change(new Commit(String.valueOf(i), Instant.EPOCH, "test"),
                        Set.of(newestFirst[i].split(" "))))
                .toList();
        return new HistoricalEvaluation(changes);
    }
}
