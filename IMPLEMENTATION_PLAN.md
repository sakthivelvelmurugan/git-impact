# GitImpact implementation plan

**December 28–31, 2026 · [Progress and handoff](PROGRESS.md) · [CLI quickstart](README.md)**

GitImpact helps developers decide which other files and tests to review before a commit or merge. Every suggestion should answer “Which change prompted this, how often did the two paths change together, and which commits show it?” Historical association is evidence for review. It cannot establish that a change is necessary.

Plan for one engineer, four eight-hour days, with seven hours of planned work and one hour of contingency per day. The first usable milestone is a local staged-change check. The dashboard and GitHub workflow use the same result. The release decision depends on reproducible behavior and an honest evaluation, with no target score to beat.

## Architecture and scope

Use one repository and a Java 21 Maven build. The shared engine, local Git reader and staged CLI are implemented. The remaining responsibilities follow the schedule below.

| Component | Responsibility |
| --- | --- |
| `core` | Plain Java records and functions for eligibility, pair counting, ranking and evidence. Accept a history snapshot and changed paths. Return ordered recommendations and a reason when results are empty. |
| `git` | JGit adapter for reading commits, paths at a revision, the index and PR diffs. Supply the same snapshot format to every caller. |
| `cli` | Picocli executable JAR for staged checks, PR summaries and offline evaluation. Run directly against a local repository without a server or database. |
| `server` | Spring Boot with JDBC and PostgreSQL. Import a bounded snapshot, expose history and run the core against stored data. Keep scoring out of SQL and controllers. |
| `web` | React and TypeScript with Vite. One dashboard for import, history, file selection, ranked relationships and evidence. Proxy API requests to the local server. |

Run PostgreSQL through Docker Compose. Run the API and frontend locally. Restrict V1 to a single user on loopback and existing local Git checkouts under a configured import root. Import by relative directory, with explicit refresh. Store repository identity, indexed revision, commit metadata and file paths. Replace a snapshot in one transaction so a failed refresh preserves the previous view. Read no file bodies for scoring. No AI, paid API, background worker or hosted service is needed.

## Recommendation contract

Pin these initial defaults before evaluation. Apply them in the CLI, dashboard, CI and benchmark.

1. Walk at most 1,000 first-parent commits through the selected revision. Skip roots and merges. Compare each commit to its parent, count distinct added or modified paths once, and treat a rename as a new path. Skip changes touching more than 50 paths before filtering. Ignore generated directories such as `node_modules/`, `target/` and `dist/` and common dependency lockfiles. Keep tests and single-file commits in the counts.
2. For a changed path A and a possible companion B, count eligible commits containing A and commits containing both. Require at least two joint commits. Rank by **joint commits divided by commits containing A**. This is a directional historical frequency. Show both counts, the percentage and up to three recent supporting commit IDs with dates and subjects.
3. Consider only companions present at the history cutoff. Exclude every input path. For multiple inputs, keep the strongest pair per companion, break ties by higher joint count then lexical path order, and return at most five distinct suggestions. Label likely tests using simple path or filename conventions without changing their rank.
4. Explain sparse history, no staged changes and no qualifying pairs separately. Never describe an empty report as proof of completeness. Suggestions return success. Invalid input and operational failures produce distinct diagnostics and a nonzero CLI exit.

**Shared acceptance fixture.** Given five eligible changes to `UserController.java`, four also touching `UserService.java` and three touching `UserControllerTest.java`, show the service first at 4/5 (80%) and the test at 3/5 (60%). A one-off companion is absent. Staging the service too removes it from the suggestions. The same revision and inputs must yield the same ordered paths, counts and evidence across surfaces.

## Four-day delivery sequence

### Monday, December 28 · Engine and staged CLI

**Depends on** development approval, Git, JDK 21 and Maven. Confirm availability of a permitted local repository with real history for the final evaluation. The controlled fixture is sufficient for development.

| Effort | Deliverable |
| --- | --- |
| 1 h | Check prerequisites, establish Maven modules and create a repeatable temporary Git fixture with known commits and staged changes. |
| 2 h | Implement the shared scoring contract and unit tests for support, directionality, ties, exclusions, noise and empty results. |
| 2 h | Read bounded history and compare HEAD to the Git index with JGit. Test mixed staged and unstaged edits, merges, renames and a new repository. |
| 2 h | Package the Picocli check, format evidence, test exit codes and record the first local quickstart. |

**Exit gate A.** A clean Maven test and package run succeeds. The executable JAR reproduces the fixture counts without PostgreSQL, ignores unstaged edits and leaves Git state unchanged. A repository without history returns a useful explanation. Record the run and revision in the tracker.

### Tuesday, December 29 · Local import and first dashboard report

**Depends on** gate A, Docker Compose, Node.js and npm. The server consumes the tested snapshot and result types.

| Effort | Deliverable |
| --- | --- |
| 1.5 h | Start local PostgreSQL, define the minimal schema and add Spring Boot configuration with environment-based credentials. |
| 2 h | Implement local import and refresh, canonical path validation, snapshot storage and a paginated commit list with changed paths. |
| 1.5 h | Add file search and an impact endpoint for one or more selected files. Test persistence, repeat imports and invalid requests against PostgreSQL. |
| 2 h | Build the React dashboard from import through history and file selection to a ranked report with counts and evidence. |

**Exit gate B.** Import the fixture, browse commits, select the controller and reproduce gate A in the browser. A single selection shows file relationships. Multiple selections exclude already included paths. A restart retains history, a repeated import creates no duplicates, and an invalid or out-of-root path cannot replace the last good snapshot.

### Wednesday, December 30 · Review experience and GitHub CI

**Depends on** gates A and B. Local branches can exercise the PR path. A live Actions run requires a GitHub repository and separate authorization for remote work.

| Effort | Deliverable |
| --- | --- |
| 2 h | Finish expandable evidence, test labels, indexed revision and refresh status. Cover loading, empty and error states, narrow screens, keyboard navigation, visible focus and readable contrast. |
| 2 h | Add a PR mode that derives changed paths from the merge base to the head and scores using history only through the merge base. Render an advisory GitHub job summary. |
| 1.5 h | Prepare a GitHub Actions workflow with sufficient Git history, read-only contents permission and no secrets or PR comments. Use the trusted base version of the tool to analyze the diff. |
| 1.5 h | Test a two-branch fixture, cross-check dashboard and CLI results, and check path traversal, symlink escapes and hostile filenames or commit text. |

**Exit gate C.** The fixture PR produces the expected advisory summary without learning from the PR itself. Suggestions never fail a check. Missing revisions and tool failures are visible. Treat repository text as untrusted in HTML, Markdown and shell contexts. A keyboard user can complete the import-to-evidence flow. Record local verification separately from any actual Actions run.

### Thursday, December 31 · Evaluation, release checks and demo

**Depends on** gate A for evaluation, gates B and C for full acceptance, and real commit history for measured results.

| Effort | Deliverable |
| --- | --- |
| 2 h | Add an offline evaluation command, popularity baseline and small hand-calculated tests for the split, metrics and future-data exclusion. |
| 1.5 h | Run the comparison on a permitted repository, repeat it, and save the counts, results, limitations and reproduction instructions. |
| 1.5 h | Rehearse setup from a clean environment, run Java and web checks, verify security and accessibility gates, and fix release blockers. |
| 2 h | Finish the README, architecture and scoring notes, CLI and CI usage, troubleshooting, demo script and final tracker entries. Rehearse the demo. |

**Exit gate D.** A second run at the same revision reproduces the recorded metrics. Setup instructions work from a clean checkout. The fixture demo completes in five minutes. List any unverified integration or missing real-data result explicitly and keep the affected gate open.

## Evaluation protocol

Use the bounded first-parent history in ancestry order, oldest first. Freeze the first 80% of eligible commits for training and reserve the newest 20% for evaluation. Use the tree at the training cutoff for available companions. Neither ranking method sees later changes or a later file inventory.

For each held-out commit with at least two eligible files, reveal each path in turn and predict the remaining paths. Compare the engine against the five most frequently edited training files, excluding the revealed path and using the same available files and path tie-break. Give each commit equal weight by averaging its trials first. Include unseen inputs and empty predictions in the denominator.

| Metric | Meaning per trial |
| --- | --- |
| Hit@5 | 1 if any of the first five suggestions matches a hidden file, otherwise 0. |
| Recall@5 | Fraction of hidden files recovered in the first five suggestions. |
| Coverage | 1 if the method returns any suggestion, otherwise 0. |

Record repository identifier, revision, cutoff, settings, exclusions, training and test counts, eligible trials and both methods’ scores side by side. Report ties, losses, sparse data and the effect of the history cap. Co-committed files are a proxy for related edits. This experiment cannot measure how many actual omissions were prevented. If real history is unavailable or there are no valid trials, report the benchmark as pending or insufficient and keep fixture checks separate.

## Demo and scope control

1. Stage only the controller in the fixture and explain the two recommendations from their counts.
2. Open the same revision in the dashboard, inspect a supporting commit and select the service too. Show that the service disappears from the report.
3. Show the PR summary and its successful advisory outcome, identifying any local simulation. Close with the comparison table and one limitation.

Spend the daily reserve on blockers first. If time slips, keep one dashboard with a ranked list, a manual refresh and a job summary. Defer graph visualization, remote cloning, accounts, live PR comments, rename tracking, background indexing and configurable scoring. Preserve the shared engine, evidence, tests and evaluation safeguards.
