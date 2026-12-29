package dev.gitimpact.core;

import dev.gitimpact.core.History.Change;
import dev.gitimpact.core.History.Commit;
import dev.gitimpact.core.ImpactReport.Outcome;
import dev.gitimpact.core.ImpactReport.Suggestion;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class CoChangeEngineTest {
    private final CoChangeEngine engine = new CoChangeEngine();

    @Test
    void directionalSupportIncludesSoloChangesAndCapsNewestEvidence() {
        History history = history("A", "A B T", "A B Once", "A B T", "A B T");
        ImpactReport report = engine.analyze(history, Set.of("A"));

        assertEquals(Outcome.SUGGESTIONS, report.outcome());
        assertEquals(List.of("B", "T"), paths(report));
        Suggestion first = report.suggestions().getFirst();
        assertEquals(4, first.together());
        assertEquals(5, first.observations());
        assertEquals(0.8, first.frequency());
        assertEquals(0.6, report.suggestions().getLast().frequency());
        assertEquals(List.of("1", "2", "3"), first.evidence().stream().map(Commit::id).toList());

        Suggestion reversed = engine.analyze(history, Set.of("B")).suggestions().getFirst();
        assertEquals("A", reversed.path());
        assertEquals(1.0, reversed.frequency());
    }

    @Test
    void keepsStrongestExplanationAndExcludesAllSelectedPaths() {
        History history = history("A B C", "A B C", "A C", "A");
        ImpactReport report = engine.analyze(history, Set.of("A", "B"));
        assertEquals(List.of("C"), paths(report));
        assertEquals("B", report.suggestions().getFirst().triggeredBy());
        assertEquals(1.0, report.suggestions().getFirst().frequency());
    }

    @Test
    void equalFrequenciesPreferHigherSupportThenLexicalPathAndTrigger() {
        History history = history("A B Z T", "A B Z T", "A B Z");
        ImpactReport report = engine.analyze(history, Set.of("A", "B", "T"));
        assertEquals("A", report.suggestions().getFirst().triggeredBy());
        assertEquals(3, report.suggestions().getFirst().together());

        History tied = history("A Z", "A Z", "A Z", "B C D", "B C D");
        assertEquals(List.of("Z", "C", "D"), paths(engine.analyze(tied, Set.of("A", "B"))));
    }

    @Test
    void capsRecommendationsAtFiveWithoutBoostingTestNames() {
        String all = "A ZTest.java E C B F D";
        assertEquals(List.of("B", "C", "D", "E", "F"),
                paths(engine.analyze(history(all, all), Set.of("A"))));
    }

    @Test
    void excludesMissingCandidatesStagedDeletionsAndNoise() {
        String all = "A B C D target/foo nested/yarn.lock";
        History source = history(all, all);
        History snapshot = new History("revision", source.changes(),
                Set.of("A", "B", "C", "target/foo", "nested/yarn.lock"));
        assertEquals(List.of("B"), paths(engine.analyze(snapshot, Set.of("A"), Set.of("C"))));
        assertEquals(Outcome.NO_ELIGIBLE_PATHS, engine.analyze(snapshot, Set.of("target/foo")).outcome());
        assertEquals(Outcome.NO_ELIGIBLE_PATHS, engine.analyze(snapshot, Set.of(), Set.of("B")).outcome());
    }

    @Test
    void ignoredSelectedPathCannotReappearAsARecommendation() {
        History history = history("A a/package-lock.json", "A a/package-lock.json");
        assertEquals(List.of(), paths(engine.analyze(history, Set.of("A", "a/package-lock.json"))));
    }

    @Test
    void distinguishesEmptyInsufficientAndUnrelatedHistory() {
        assertEquals(Outcome.NO_CHANGES, engine.analyze(history(), Set.of()).outcome());
        assertEquals(Outcome.NO_HISTORY, engine.analyze(history(), Set.of("A")).outcome());
        assertEquals(Outcome.INSUFFICIENT_HISTORY, engine.analyze(history("A B"), Set.of("A")).outcome());
        assertEquals(Outcome.INSUFFICIENT_HISTORY, engine.analyze(history("B", "B"), Set.of("A")).outcome());
        assertEquals(Outcome.NO_MATCHES, engine.analyze(history("A B", "A C"), Set.of("A")).outcome());
    }

    @ParameterizedTest
    @ValueSource(strings = {"web/node_modules/x", "dist/file", "module/target/class", "a/package-lock.json"})
    void filtersExactNoiseNames(String path) {
        assertTrue(PathRules.ignored(path));
        assertFalse(PathRules.ignored("src/retarget/path.java"));
        assertFalse(PathRules.ignored("src/build.gradle"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"src/test/java/A.java", "tests/a.py", "ATest.java", "f.spec.ts", "f_test.go"})
    void labelsLikelyTests(String path) {
        assertTrue(PathRules.likelyTest(path));
        assertFalse(PathRules.likelyTest("src/Contest.java"));
    }

    private static List<String> paths(ImpactReport report) {
        return report.suggestions().stream().map(Suggestion::path).toList();
    }

    // One space-separated change per row, newest first.
    private static History history(String... rows) {
        List<Change> changes = IntStream.range(0, rows.length)
                .mapToObj(i -> new Change(new Commit(Integer.toString(i), Instant.EPOCH, "example"),
                        Set.copyOf(Arrays.asList(rows[i].split(" ")))))
                .toList();
        Set<String> files = changes.stream().flatMap(c -> c.paths().stream()).collect(Collectors.toSet());
        return new History("revision", changes, files);
    }
}
