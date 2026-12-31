# GitImpact

Check staged changes for files and tests worth another look. GitImpact counts how often two paths changed together and shows the commits behind each suggestion. A frequent pairing can be intentional or coincidental. Use the report to guide review.

Use the **local dashboard** to explore a checkout, the **CLI** to check staged changes, or the **PR command** to compare branches. All three use the same Java engine.

![GitImpact dashboard showing the two suggestions for UserController.java with supporting commits](docs/dashboard.png)

In a [five-repository benchmark](benchmarks/README.md) covering 1,757 trials, GitImpact achieved 49.99% mean Hit@5 versus 42.48% for file popularity. It won on three projects and lost on two. See the [verification record](PROGRESS.md).

## Run locally

### Open the dashboard

On Windows x64, use PowerShell with JDK 21, Maven 3.9, Git, Node.js 22.12+ or 24, npm and Windows `tar.exe`. From the repository root, run the native launcher.

```powershell
.\scripts\gitimpact.ps1 start
```

The first start builds the app, generates the example checkout and downloads a checksum-pinned [PostgreSQL 16.16 Windows package](https://repo.maven.apache.org/maven2/io/zonky/test/postgres/embedded-postgres-binaries-windows-amd64/16.16.0/). It starts a private database on `127.0.0.1:55432` and serves the dashboard and API together on port 8080. It requires no container runtime, administrator login or Windows service. Later starts reuse the build and database.

Open [GitImpact](http://127.0.0.1:8080/). Choose **Import repository → demo → Import snapshot** on the first visit. Expand a suggestion to inspect the supporting commits. Select `UserService.java` too and choose **Analyze impact** to see why only one suggestion remains.

| From the project root | Result |
| --- | --- |
| `.\scripts\gitimpact.ps1 status` | Check the server, database and current snapshot |
| `.\scripts\gitimpact.ps1 stop` | Stop this project's processes while keeping the data |
| `.\scripts\gitimpact.ps1 start -Build` | After stopping, rebuild and verify the app after source changes |

Put trusted checkouts inside `.gitimpact-local` or set `$env:GITIMPACT_IMPORT_ROOT` before starting. Import by relative directory. **Refresh** reimports HEAD. The dashboard stores a single snapshot and analyzes the files you select. The CLI reads the Git index. Keep the ignored `.gitimpact-runtime` directory private. Its credentials are encrypted for your Windows account.

### Package the Windows app

After verifying the server JARs and the web build, use `.\scripts\package-windows.ps1` to create `target/release/GitImpact-windows-x64.zip` and its SHA-256 checksum. Copy both outputs elsewhere if you need to retain them across a Maven clean. The ZIP includes the launcher, application JARs, built frontend, example generator and benchmark CSV. It excludes your local repositories, credentials and database. Follow [the Windows guide](docs/WINDOWS.md) in the extracted copy.

### Build the CLI

Use JDK 21, Maven 3.9 and Git. Run these commands from the GitImpact root in PowerShell. On macOS or Linux, use `mvn` in place of `mvn.cmd`. The first build downloads dependencies from Maven Central.

```powershell
mvn.cmd -B -ntp clean verify
java -jar cli/target/gitimpact.jar check --help
```

`verify` runs unit tests, packages the executable JAR and exercises it in separate JVMs against temporary Git repositories. For a quick rebuild without the packaged integration tests, use `mvn.cmd package`.

### Optional Compose setup

After the Maven build above, start Docker Desktop. Use Node.js 22.12+ or 24 and npm. Run the following from the project root.

```powershell
New-Item -ItemType Directory -Force .gitimpact-local | Out-Null
if (!(Test-Path .gitimpact-local/demo)) {
  java -cp cli/target/gitimpact.jar examples/CreateDemo.java .gitimpact-local/demo
}
npm.cmd --prefix web ci
npm.cmd --prefix web run build
docker compose up -d --build --wait
```

The native and Compose modes use separate databases and share dashboard port 8080. Stop the native launcher before using Compose. The [dashboard walkthrough](#open-the-dashboard) applies to either mode.

Use `docker compose stop` to stop both services and `docker compose up -d` to restart them. Rebuild the JAR, frontend and Compose image after source changes. See the [demo and test guide](docs/DEMO.md) and [troubleshooting](docs/TROUBLESHOOTING.md).

### Try the example

```powershell
$demo = java -cp cli/target/gitimpact.jar examples/CreateDemo.java
git --no-optional-locks -C "$demo" status --short
java -jar cli/target/gitimpact.jar check --repo "$demo"
```

The example creates a new temporary repository with six deterministic commits. Only `UserController.java` is staged. An edit to `UserService.java` is deliberately left unstaged. The report includes the following results.

| Suggested path | Joint changes | Historical frequency |
| --- | ---: | ---: |
| `UserService.java` | 4 of 5 | 80% |
| `UserControllerTest.java` | 3 of 5 | 60% |

Each result includes up to three supporting commits, newest first. Inspect one and try staging the service in the example.

```powershell
git -C "$demo" show --stat d557d25b2f69
git -C "$demo" add -- UserService.java
java -jar cli/target/gitimpact.jar check --repo "$demo"
```

Only the test remains. Its strongest link is now to the service at 3/4 (75%). Run the example generator again to get a fresh checkout. It also accepts a new directory name as its only argument and refuses to reuse an existing directory.

### Check your own project

Stage the files you intend to commit in your existing working tree. Point GitImpact at a directory in that checkout.

```powershell
java -jar cli/target/gitimpact.jar check --repo "D:\path\to\your-project"
```

Omit `--repo` to search from the current directory upward. The JAR is self-contained and needs Java 21. Checks run locally without a database, server, API key or network access. GitImpact compares the on-disk index to HEAD. It does not stage files, modify working files, create commits or install hooks. Untracked files, intent-to-add placeholders and unstaged edits do not trigger suggestions.

| Exit | Meaning |
| --- | --- |
| 0 | Check completed, including reports with suggestions, no history or no staged changes |
| 1 | Repository read failure or unresolved index conflict |
| 2 | Invalid arguments, missing directory or no usable working tree |

## Evaluate a repository

Run an offline comparison on a local repository with enough multi-file history. Use the repository root or a bare repository. Pin a full commit ID with `--revision` for repeatable results, or omit it to use HEAD.

```powershell
java -jar cli/target/gitimpact.jar evaluate --repo "D:\path\to\your-project"
java -jar cli/target/gitimpact.jar evaluate --help
```

The command uses older commits to predict hidden files in newer ones. Add `--csv` for machine-readable results. If no held-out commit has companions, the command explains why and returns exit code 2. The [benchmark report](benchmarks/README.md) includes the method, limitations, raw results and exact commands for all five projects.

## Reading the evidence

For a staged input A, the score for B is the number of eligible commits touching both A and B divided by the number touching A. A change to A alone still counts in the denominator. The percentage describes observed history. It does not estimate the probability that you forgot B.

- Walk up to 1,000 first-parent commits from HEAD. Skip roots, merges and commits touching more than 50 paths. The size check includes deleted and ignored paths.
- Count added and modified paths once per commit. Treat renames as a new path. Ignore common output directories and dependency lockfiles listed in [PathRules](core/src/main/java/dev/gitimpact/core/PathRules.java).
- Require at least two joint changes. Only suggest paths still present at HEAD. Suppress every staged path, including deletions. A deletion alone does not trigger recommendations.
- Use the strongest link for each candidate. Sort by frequency, then joint count, then path in lexical order. Show up to five files. The likely-test label uses name and directory conventions and does not affect the score.
- Evidence dates use UTC. Shallow checkouts, new files, merge-heavy workflows and renamed paths may have limited evidence. An empty report cannot establish that the change is complete.

## Project layout

| Module | Purpose |
| --- | --- |
| [core](core) | Immutable history and report records, filtering and directional scoring without runtime dependencies |
| [git](git) | JGit readers for a revision, first-parent changes and the index |
| [cli](cli) | Picocli command, text output and packaged integration tests |
| [server](server) | Spring Boot REST endpoints and a transactional PostgreSQL snapshot |
| [web](web) | React and TypeScript dashboard with Playwright tests |

The scoring entry point is [CoChangeEngine.analyze](core/src/main/java/dev/gitimpact/core/CoChangeEngine.java). Supply a snapshot from [GitHistory.read](git/src/main/java/dev/gitimpact/git/GitHistory.java) and repository-relative paths using forward slashes. Callers can separately supply deleted paths for exclusion.


## Review a pull request locally

```powershell
java -jar cli/target/gitimpact.jar pr --repo . --base main --head HEAD
```

Both commits and their common ancestor must exist locally. JGit finds the merge base, reads history up to that commit and compares its tree with the head. The command never checks out PR code. It excludes deleted paths and paths already changed in the PR. Use `--paths-file` for an optional list of triggers, one per line.

The [PR workflow](.github/workflows/gitimpact-pr.yml) builds the CLI from the base branch using Java 21. It reads PR objects, publishes an advisory job summary and has read-only contents permission. It runs only on pull request events, so the base branch must already contain the tooling.


## Supporting docs

- [Architecture and security decisions](docs/ARCHITECTURE.md)
- [Troubleshooting](docs/TROUBLESHOOTING.md)
- [Five-minute demo and release checks](docs/DEMO.md)
- [90-second recruiter walkthrough and résumé bullets](docs/RECRUITER.md)
