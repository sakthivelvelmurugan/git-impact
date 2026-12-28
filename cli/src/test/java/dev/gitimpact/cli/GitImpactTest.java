package dev.gitimpact.cli;

import dev.gitimpact.core.History.Commit;
import dev.gitimpact.core.ImpactReport;
import dev.gitimpact.core.ImpactReport.Suggestion;
import org.junit.jupiter.api.Test;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class GitImpactTest {
    @Test
    void escapesTerminalControlsInRepositoryTextAndRoundsNonIntegralPercentages() {
        var commit = new Commit("1234567890abcdef", Instant.EPOCH, "hello\033[31mworld");
        var suggestion = new Suggestion("A\nB", "C\rD", 2, 3, false, List.of(commit));
        StringWriter out = new StringWriter();
        GitImpact.print(new ImpactReport(ImpactReport.Outcome.SUGGESTIONS, List.of(suggestion)),
                new PrintWriter(out));
        assertTrue(out.toString().contains("1. A?B"));
        assertTrue(out.toString().contains("C?D in 2/3 commits (66.7%)"));
        assertTrue(out.toString().contains("hello?[31mworld"));
        assertFalse(out.toString().contains("\033"));
    }
}
