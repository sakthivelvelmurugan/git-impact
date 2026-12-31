# GitImpact progress tracker

## December 31, 2026 · Native Windows 0.1.0

The Windows checkout was fast-forwarded from `710f1cd` to the cloud handoff at `771f718`. The following local checks supersede the earlier cloud environment limitations. Use [the native launcher](README.md#open-the-dashboard) for the dashboard, [the demo](docs/DEMO.md) for verification and [the package guide](docs/WINDOWS.md) for the standalone Windows ZIP.

- `mvn.cmd -o -B -ntp clean verify` passed all 37 tests with no skips. The frontend passed a clean lockfile install, TypeScript checking and the Vite production build.
- All 10 Chrome checks passed. A fresh extraction of the Windows ZIP initialized an empty native database and passed the keyboard-only first import. The original database was restored before the nine dashboard tests, including real Gson, narrow-screen layout, API pagination, evidence, focus restoration and automated accessibility checks.
- The package test compared each of the 18 files against its original and verified the standalone CLI version. The tested local ZIP has SHA-256 `D5DF343B9949BE64629317B7639DC7DA7B48259BE2391FB1D13A50CFD8B05320`. Each build produces its own checksum file.
- Fixed the first-run impact error and invalid directory messages. Directory discovery now excludes Windows junctions that point outside the import root. The API rejects absolute and out-of-root imports. A live external-junction probe confirmed the directory was absent from the picker and the API returned HTTP 400.
- Fixed a refresh race that returned users to the report after they navigated to commit history. Repeated both affected Chrome tests three times. All six runs passed.
- Ran native PostgreSQL 16.16 at `127.0.0.1:55432` with an isolated non-superuser application role. The API and dashboard share `127.0.0.1:8080`. Database and server restarts preserved the revision and import timestamp. A temporary constraint on the demo database forced the last metadata insert to fail. The API returned HTTP 422 with a clear message. All 24 prior rows and their PostgreSQL row versions survived unchanged. The constraint was removed.
- Verified the demo staged CLI, packaged two-branch PR checks and matching browser evidence. Replayed all five [pinned benchmarks](benchmarks/results.csv) with the 0.1.0 JAR. All 1,757 trials reproduced the recorded metrics. The equal-repository mean Hit@5 was 49.99% against 42.48% for popularity.
- Live GitHub Actions remains unverified. No hosted CI, deployment or public release was triggered. The previous timestamps and runtime caveats below describe earlier checkpoints.

## Earlier cloud handoff

**December 31 final handoff pass (05:34 IST)** — Final branch check completed. Review branch `gitimpact/mvp` was at `e2c5e287a7f0b8834bb286cddb3fbff958c7fbbb`; `main` remains unchanged at `cb6637b61becaaf41f3eaa9ccbd0e3cddbdc9662`. The deliverable includes the complete planned MVP: Java 21 shared engine and CLI, JGit history reader, controlled fixture, evaluation command and five-repository evidence; Spring/JDBC/PostgreSQL snapshot APIs with bounded import and path safety; responsive React dashboard; merge-base PR mode; read-only PR-only advisory workflow; tests, screenshots and setup/demo/recruiter documentation. Previously executed local evidence remains attributed to its documented engine version. The December 30 hardening changes and all December 31 cloud checkpoints are saved but not runtime-reverified here.

**Final verification status** — Implemented and source-audited: complete. Previously tested and retained: CLI fixture, 31-test Maven run, dashboard/Compose/PostgreSQL/browser walkthrough, PR simulation and duplicated benchmark evaluation as documented below. Blocked in this cloud environment: a fresh Maven clean build, PostgreSQL/Compose run, npm/TypeScript build, browser E2E, local PR simulation, and hosted Actions. Java 21, Git, Node and npm were present; Maven, Docker and authenticated private checkout were unavailable. No test is claimed as passing without execution. No main change, PR, merge, deployment, hosted CI run, paid resource, credential, or external message was used.

**December 31 release pass (04:34 IST)** — Checked the cloud filesystem for a preinstalled Maven or Docker runtime; neither is present. Java 21, Git, Node and npm remain available, but the private checkout cannot be materialized in the shell because GitHub HTTPS authentication/certificate handling is unavailable. The connected GitHub API remains usable, and the review branch was re-read without finding a high-confidence source defect suitable for an unexecuted change. No build, integration, browser, or hosted CI result was invented; the pending checks remain listed below.

**December 31 release pass (03:30 IST)** — Re-probed the cloud shell: Java 21.0.13.1, Git 2.56.1, Node and npm are available; Maven and Docker are still absent. No checkout or runtime test could be executed, and no hosted Actions run was triggered. The branch remains source-audited and unchanged since the 02:28 checkpoint; no speculative code edits were made. Remaining release checks are explicitly pending: Maven clean verification, PostgreSQL/Compose persistence and rollback, frontend build, browser E2E, local two-branch PR simulation, and live Actions.

**December 31 release pass (02:28 IST)** — Re-read the actual current source and plan, including `HistoricalEvaluation`, the CLI evaluator, import path guard, REST validation, dashboard API client, Compose file, PR workflow and benchmark data. Static review found the chronological evaluator, training-only inventory, commit-weighted metrics, advisory workflow restrictions and path containment consistent with the documented protocol. Branch integrity was confirmed: `main` remains at `cb6637b61becaaf41f3eaa9ccbd0e3cddbdc9662`, the review branch is at `df66b5cc79943e969bb78d645026e3e4769071b0`, and GitHub reports zero Actions runs. No hosted run was started. The shell still has no Maven or Docker and cannot authenticate a private checkout because of its certificate chain, so runtime checks remain blocked and no passing claim was added.

## Earlier implementation notes

**December 31 release pass (01:32 IST)** — Re-read the current review branch at `276860cade4d0c7707c12659946aab24e5d43ccb`, including the plan, benchmark protocol/results, CLI PR mode, advisory workflow, server validation, dashboard, demo and tests. A cloud shell probe found Java 21.0.13.1, Git 2.56.1, Node and npm, but no Maven or Docker; an authenticated HTTPS checkout was unavailable because the shell rejected GitHub's certificate chain. No private source was modified outside the connected GitHub API. Static review found no safe, evidence-backed code defect to change without runtime verification. Maven, PostgreSQL/Compose, frontend build, browser E2E, local PR simulation and hosted Actions remain unrun in this environment; prior local results remain attributed to the earlier implementation version and are not re-claimed for the hardening commits. The branch remains the deliverable and is ready for a runtime-enabled release check.

**Current checkpoint** — The review branch contains the complete MVP implementation plus a final shared-engine exclusion fix, bounded history pagination, and deterministic API path ordering saved during the December 30 cloud pass. The earlier local verification record remains attributed to the implementation version documented below. Live GitHub Actions remains unverified.

**December 30 cloud pass** — Inspected the current branch and corrected a real edge case in the shared engine: when an ignored selected path was supplied alongside an eligible path, the ignored path could still be returned as a companion. Candidate exclusion now uses the eligible input set, with a regression test covering an ignored lockfile selection. The server now rejects negative offsets and limits history pages to 200, and SQL orders each commit's returned paths deterministically. These edits were committed directly to `gitimpact/mvp`; no shell, Maven, Docker, PostgreSQL, Node/npm, browser, or hosted Actions runtime was available in this pass, so the new test and the existing release checks remain unrun here.

**December 30 follow-up pass** — Hardened the impact API for a direct request before import: it now returns a clear client-facing “Import a repository before analyzing impact” validation error instead of leaking an empty-query database exception. This was committed on the review branch. No cloud shell/runtime was available to execute the new test or rerun Maven, Compose/PostgreSQL, npm, browser, or hosted Actions checks.

**December 30 REST hardening pass** — Added explicit validation for JSON `null` bodies on import and impact endpoints, preventing null dereferences and keeping malformed requests on the documented 400-level path. Saved on `gitimpact/mvp`. Runtime verification remains blocked by unavailable Maven, Docker/PostgreSQL, npm, browser, and hosted Actions environments.

**December 30 release-hygiene pass** — Re-read the current implementation, benchmark protocol/results, PR command, workflow, demo guide, and integration tests. The shared engine, CLI evaluation, merge-base PR mode, dashboard, import security, Compose setup, documentation, screenshots, and prior local evidence remain present on the review branch. No additional runtime claims are made: this cloud environment still has no Maven/Docker/PostgreSQL/npm/browser execution or hosted Actions run. The branch is ready for a runtime-enabled release pass rather than further speculative edits.

**December 30 final handoff checkpoint** — Review branch head verified at `5147a91f76647fd8197bbcb8d55c9a28b88d9607` before this checkpoint. The deliverable includes the full planned MVP, the earlier recorded local verification (CLI, server, dashboard, PostgreSQL, browser, PR simulation, and five-repository evaluation), plus the cloud hardening commits from this window. Implemented and previously tested evidence is retained; the ignored-selection regression, pagination/API hardening, and null-body validation added in this window are not runtime-verified here. No main-branch changes, PR, merge, deployment, hosted CI run, credential, or paid resource was used.

**Handoff status** — Ready for a runtime-enabled release check. Required commands remain `mvn -B -ntp clean verify`, `npm --prefix web ci`, `npm --prefix web run build`, Compose/PostgreSQL startup, browser E2E, and the local PR/workflow simulation. Live GitHub Actions is intentionally unrun. Do not describe these blocked checks as passing.

**Next action** — Continue on `gitimpact/mvp` in the private repository `sakthivelvelmurugan/git-impact`. The requested work windows are December 29, 30 and 31 from 1:32 AM to 6:32 AM IST. Complete the entire [MVP](IMPLEMENTATION_PLAN.md) as early as possible. Work across all remaining milestones as dependencies allow. The dates in the plan and table below indicate the original estimates only. Aim to save the final verified handoff by 6:20 AM IST on December 31, ahead of the 6:32 AM IST deadline. Use included plan capacity and free resources only. Do not initiate purchases, trigger hosted CI, deploy or merge. Record unexecuted checks and blockers explicitly.

**Starting state** — Gate A began in an empty local Git repository. Build outputs, the example checkout and the public benchmark checkout are ignored by Git. In a fresh workspace, build the CLI and regenerate the fixture using the [quickstart](README.md). The pinned public benchmark revision is recorded below.

## Milestones

| Date in 2026 | Gate | Budget including reserve | Status | Verification record |
| --- | --- | --- | --- | --- |
| Dec 28 | A · Shared engine and staged CLI | 8 h | Complete | Clean build, 25 tests passed, fixture and Gson checks passed |
| Dec 29 | B · Import, history and dashboard | 8 h | Verified locally | Compose, API, PostgreSQL, CLI parity, demo and Gson passed |
| Dec 30 | C · Accessible review and advisory CI | 8 h | Verified locally | Chrome, keyboard, axe, PR simulation and local summary checks passed. Live Actions unverified |
| Dec 31 | D · Benchmark, release checks and demo | 8 h | Local demo ready | Five pinned evaluations reproduced. Screenshots and setup saved |

Mark a gate complete only after its acceptance checks in the plan pass. If blocked, record the missing dependency and continue independent work. Keep live GitHub verification separate from a local PR simulation.

## Acceptance checklist

### A · December 28

- [x] Check Java 21, Maven and Git. Identify a permitted benchmark checkout and suitable revision.
- [x] Save the repeatable fixture and verify the 4/5 and 3/5 results, minimum support, noise filters and stable ordering.
- [x] Verify the packaged CLI against staged, unstaged, empty and invalid inputs. Confirm it leaves the working tree and index unchanged.
- [x] Record passing test and package commands and the fixture revision.

#### Gate A verification

- Windows 11, JDK 21.0.8, Maven 3.9.11, Git 2.52.0.windows.1. No server or database was started.
- `mvn.cmd -B -ntp clean verify` built `cli/target/gitimpact.jar`. All 25 tests passed with none skipped. The breakdown was 15 core, 6 Git, 1 CLI output and 3 packaged integration tests. See each module's `target/surefire-reports` and the CLI's `target/failsafe-reports` after a build.
- `java -cp cli/target/gitimpact.jar examples/CreateDemo.java .gitimpact-local/demo` created the local demo at revision `7a03d6ef00a316e870d42a6caf102a190abb29f2`. The generator only accepts a new directory. Omit the directory to create a fresh temporary copy.
- `java -jar cli/target/gitimpact.jar check --repo .gitimpact-local/demo` returned success. The staged controller yielded the service at 4/5 (80%) and the test at 3/5 (60%). In a separate test copy, staging the service left just the test at 3/4 (75%). The index bytes, working diff, staged diff and status matched before and after the check.
- The first integration run detected a native `git diff` index refresh in the test setup. Isolating each command confirmed that the CLI left the bytes unchanged. The test now disables that refresh and captures index bytes immediately around the JAR.
- Public [Gson checkout](https://github.com/google/gson/tree/e44a74aa314719656369f5f6773fe0d358f8a8cd) in `.gitimpact-local/gson`, revision `e44a74aa314719656369f5f6773fe0d358f8a8cd`. Of 1,000 first-parent entries, 895 had a single parent before noise filtering. A separate temporary copy with only `Gson.java` staged returned `GsonBuilder.java` at 19/56 and `GsonTest.java` at 16/56. Independent native Git counts matched. This checks co-change counts only. The chronological evaluation remains pending.

### B · December 29

- [x] Verify Compose, PostgreSQL, Node.js and npm. Test import, refresh, restart, snapshot preservation on failure and directory restrictions.
- [x] Browse commits and changed paths. Confirm single-file and multi-file results match the CLI for the same snapshot.
- [x] Record API integration checks, frontend build and the browser walkthrough.

### C · December 30

- [x] Check keyboard access, focus, contrast, narrow screens, empty states and recoverable errors.
- [x] Verify PR history cutoff, advisory exit status, tool errors, safe text rendering and read-only workflow permissions locally.
- [x] Save local summary evidence. Live GitHub Actions remains unverified.

### D · December 31

- [x] Validate the chronological split and metric calculations on a known example. Include trials with no suggestions.
- [x] Run both methods twice on the same real history. Save reproducible results, sample sizes and limitations.
- [x] Verify setup instructions, automated checks and the five-minute demo. List remaining issues and release status.

## Benchmark record

The [benchmark report](benchmarks/README.md) covers five pinned public repositories and 1,757 trials on 376 held-out multi-file commits. The following means weight repositories equally. The illustrative controller counts in the plan are separate fixture checks.

| Method | Hit@5 | Recall@5 | Coverage |
| --- | --- | --- | --- |
| Co-change frequency | 49.99% | 34.93% | 73.82% |
| Training history popularity | 42.48% | 22.40% | 100.00% |

Local verification on December 29 used `mvn.cmd -o -B -ntp clean verify` with cached dependencies. All 31 tests passed. Two runs of the packaged `evaluate --csv` command returned identical results. An independent calculation from native Git agreed on all five splits, counts and metrics to eight decimal places. See [raw data](benchmarks/results.csv). If the engine changes, rerun the evaluation or clearly attribute these results to the earlier implementation.

## Resume log

At each stopping point, update the active gate and next action above, then append a row. Include exact commands and observed outcomes or link to the saved evidence. Record outstanding local changes if there is no commit.

| Checkpoint | Work saved | Verification and blockers | Resume from |
| --- | --- | --- | --- |
| Planning | Implementation plan and tracker | Empty repository confirmed | Gate A prerequisites |
| A · Verified Dec 29 IST | Maven parent, core, git, cli, tests, demo generator, README, Git ignore and attributes files, plan and tracker | Clean verification passed. All project changes are local and uncommitted. | Await next instruction, then verify Compose, PostgreSQL, Node.js and npm for gate B. |
| Cloud setup · Dec 29 IST | Option A selected for the remaining milestones | Verified the supplied private repository was empty before setup. The laptop's GitHub CLI session is local. Cloud access requires a separate connection. | Preserve the verified baseline on `main`. Resume from `gitimpact/mvp` and save progress there without merging or deploying. |
| Cloud handoff · Dec 29 IST | Verified `main` at `cb6637b` and connected the private review branch | Three cloud schedules were active when checked, with five hourly starts per date from 01:32 through 05:32 IST and a requested stop by 06:32. No overnight run had executed at setup. | All three schedules now cover the entire MVP. Record actual test evidence and any missing cloud tools here. |
| Evaluation · Dec 29 IST | Added CLI evaluation, tests, CSV and benchmark report on the review branch | Repeated on Gson, Flask, Ky, Chi and ripgrep. Both wins and losses retained. | Finish the dashboard, advisory CI, accessibility, release checks, technical demo and evidence-backed résumé notes. |
| Laptop · Dec 29 IST | Fixed the build, full-stack runtime, dashboard, accessibility and PR analysis on top of `dc80311` | Local checks below passed. Hosted Actions was not run. | Preserve verified behavior, rerun relevant tests after edits and keep work on `gitimpact/mvp`. |


## Laptop verification on December 29, 2026

- Windows, JDK 21.0.8, Maven 3.9.11, Node 24.14.1 and npm 11.11. The server uses Spring Boot 3.5.14. Compose serves the built React app and API at [127.0.0.1:8080](http://127.0.0.1:8080/) with PostgreSQL 16.
- `mvn.cmd -o -B -ntp clean verify` succeeded. Windows passed 34 tests and skipped the symlink test because link creation was unavailable. The same compiled path guard suite ran through JUnit in an isolated Linux Java 21 container. All three passed, covering the skipped case.
- `npm.cmd --prefix web ci`, `npm.cmd --prefix web test`, `npm.cmd --prefix web run build` and `docker compose up -d --build --wait` succeeded. Six Playwright tests passed in Chrome with `GITIMPACT_TEST_GSON=1`. Automated axe checks covered the report, dialog and history. Escape returns keyboard focus to the import button. See [desktop](docs/dashboard.png) and [375px mobile](docs/mobile.png).
- Checked repeat imports, invalid directory rejection with snapshot preservation, restart persistence, file search, history pagination, input validation and evidence. Demo controller returned 4/5 and 3/5. Selecting the service too left 3/4 for the test. Pinned Gson imported 880 eligible commits and 320 files. The top results were 19/56 and 16/56. The tests restored the demo.
- The packaged PR command passed an isolated diverged-branch test using the original common ancestor. The test also covered deleted paths, invalid revisions and unchanged repository state. Reviewing this branch locally against the root-only main returned an advisory with no eligible history and exit code 0. Local checks parsed the workflow YAML, confirmed read-only contents and PR-only events, syntax-checked all four shell steps and verified that synthetic HTML, heading and backtick text received four-space code indentation in the summary.
- Replayed all five pinned `evaluate --csv` runs and compared each result with [results.csv](benchmarks/results.csv). All matched, including all 1,757 trials. The shared scoring logic is unchanged.
- Live Actions remains unverified. No hosted CI, merge, PR creation or deployment was requested for this check. Automated accessibility checks cover the exercised views and do not establish complete WCAG conformance.

## Earlier cloud pass - December 29, 2026

Implemented on review branch from the verified baseline:

- Added Spring Boot 3.4.5 server with PostgreSQL JDBC snapshot tables, transactional bounded import, paginated commits, file search and shared-engine impact API.
- Added canonical import-root validation using normalized paths; refresh deletes and replaces the snapshot inside one transaction, so failed validation/parsing does not replace prior data.
- Added responsive React + TypeScript dashboard with keyboard-visible focus, multi-selection, loading/empty/error status messaging and expandable commit evidence.
- Added Docker Compose for PostgreSQL/API, a PR-only read-only advisory workflow, a five-minute demo guide and a path traversal regression test.

Cloud limitations: the connected GitHub API permitted repository inspection and direct branch writes, but did not provide an authenticated shell checkout, Docker daemon, PostgreSQL, Node/npm, or browser runtime. Therefore the new server/web/integration checks are saved but not claimed as executed. The workflow is intentionally not triggered remotely. The existing CLI and benchmark results remain attributed to commit 5c1ef45 and were not retuned.

Resume/release checks: run mvn -B -ntp clean verify, docker compose up --build, cd web && npm ci && npm run build, and the local two-branch PR simulation described in docs/DEMO.md. Review the workflow's Maven-built CLI PR command before enabling it: the current CLI branch may need a final pr subcommand implementation if it is not already present.


### Follow-up correction - December 29, 2026

- Added the Java CLI `pr` command used by the advisory workflow. It resolves base and head revisions, reads only the changed-path file, scores the history at the base cutoff, and returns an advisory success status.
- Verified by repository inspection that the review branch advanced fast-forward from 8e49eea to aeb0ee0. No hosted Actions, Docker, PostgreSQL, Node/npm, or browser execution was authorized or available in this pass; these remain unrun rather than passing.


### Cloud verification pass - December 29, 2026, 02:32 IST

- Hardened repository import with real-path containment, blocking symlink escapes as well as normalized traversal; extracted the policy into PathGuard and added regression coverage.
- Reworked the PR workflow so it checks out and builds only the trusted base revision, fetches the PR object without executing PR code, computes the merge base, and passes that cutoff to the advisory CLI. It remains PR-only with contents: read and no push, schedule, comment, or secret use.
- Environment probe: Java 21.0.13 and Git are available; Node/npm are available. Maven and Docker are unavailable, so Maven compilation, PostgreSQL/Compose integration, browser automation, and a live Actions run remain unexecuted. No check is claimed as passing without execution.


- Split PostgreSQL schema creation into four explicit JDBC statements and saved the fix at the current review head. This was a code-review hardening change; runtime verification remains blocked by unavailable Maven/Docker/PostgreSQL.


### Cloud polish pass - December 29, 2026, 04:28 IST

- Added visible dashboard loading states for file indexing, filtering, import, and impact analysis, with aria-busy/status messaging and a clear no-results state.
- Added architecture/security decisions, troubleshooting guidance, a five-minute demo reference, and a 90-second recruiter walkthrough with three evidence-linked résumé bullets.
- These changes were saved without claiming browser or TypeScript execution; Maven, Docker/PostgreSQL, and browser tooling remain unavailable in the environment.


## Release handoff checkpoint - December 29, 2026

Review branch: gitimpact/mvp
Handoff commit: this checkpoint

### Implemented

- Shared Java 21 recommendation engine, JGit history reader, staged CLI, evaluation command, fixture, benchmark report and CSV.
- Spring Boot/JDBC/PostgreSQL server module with bounded transactional import, pagination, file search, impact API, real-path containment and symlink/traversal regression tests.
- React/TypeScript dashboard with multi-selection, evidence expansion, responsive layout, focus styling, status messaging, loading states, and advisory wording.
- Merge-base-aware PR command and PR-only read-only workflow that builds trusted base code, escapes summary text, and never executes PR source.
- Compose setup, architecture/security notes, troubleshooting guide, five-minute demo, recruiter walkthrough, and résumé bullets.

### Previously tested and retained

The branch preserves the earlier recorded CLI verification: 31 Maven tests, controlled 4/5 and 3/5 fixture behavior, CLI state preservation, two identical packaged evaluations, and the five-repository benchmark. Those results are attributed to the earlier engine version and were not retuned.

### Not executed in this cloud environment

Maven clean verification, PostgreSQL/Compose integration, npm/TypeScript build, browser walkthrough, two-branch local PR simulation, and live GitHub Actions run. Java 21, Git, and Node/npm were detected; Maven, Docker, PostgreSQL, and browser automation were unavailable. No screenshot was captured. These checks remain open and are not represented as passing.

### Reviewer commands

- mvn -B -ntp clean verify
- docker compose up --build
- cd web && npm ci && npm run build
- Follow docs/DEMO.md for the fixture, dashboard, and two-branch PR simulation.
- Inspect .github/workflows/gitimpact-pr.yml before enabling remote Actions.

No changes were made to main, no PR was opened, no deployment or hosted CI run was triggered, and no paid resource was used.
