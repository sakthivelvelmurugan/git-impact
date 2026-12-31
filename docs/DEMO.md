# Five-minute GitImpact demo

Follow the [local setup](../README.md#open-the-dashboard) once before presenting. On Windows, check the native server with `.\scripts\gitimpact.ps1 status`. The demo repository has six commits and five eligible changes because the root has no parent.

## Walkthrough

1. Run `git --no-optional-locks -C .gitimpact-local/demo status --short`. The generator stages the controller and leaves the service edit unstaged.
2. Run `java -jar cli/target/gitimpact.jar check --repo .gitimpact-local/demo`. The service changed with the controller in four of five eligible commits. The test changed with it in three. Both meet the two-commit minimum.
3. Open [the dashboard](http://127.0.0.1:8080/). Choose **Import repository → demo → Import snapshot** if needed. Expand the test suggestion. Open **Commit history** and expand **Validate user IDs** to see the three paths together. Compare with the [desktop](dashboard.png) and [mobile](mobile.png) screenshots.
4. In **Impact report**, select the service as well and choose **Analyze impact**. Only the test remains, linked to the service in three of four commits. Clear the selection and analyze `Preferences.java` to demonstrate limited history.
5. Show the [benchmark](../benchmarks/README.md). Across five repositories, co-change beat popularity on three and lost on two. These metrics describe historical co-edits. They cannot measure prevented bugs.

## Verify locally

Stop the native app before rebuilding on Windows. Run `.\scripts\gitimpact.ps1 start -Build` to run the Maven tests, package the JARs, build the frontend and start both services. The [two-branch test](../cli/src/test/java/dev/gitimpact/cli/GitImpactIT.java) creates an isolated repository, diverges the base and head, verifies the merge base, excludes a deletion and checks an invalid revision. To review an existing branch, use `java -jar cli/target/gitimpact.jar pr --repo . --base main --head HEAD`. A base containing only a root commit produces an advisory about insufficient history.

With Chrome installed and the dashboard running, you can test the first import on an empty database. This test refuses to replace a populated snapshot.

```powershell
$env:GITIMPACT_TEST_EMPTY = '1'
npm.cmd --prefix web run test:e2e -- first-import.spec.ts
Remove-Item Env:GITIMPACT_TEST_EMPTY
```

Once **demo** is imported, run the regression suite from the project root.

```powershell
npm.cmd --prefix web test
npm.cmd --prefix web run test:e2e
```

The suite checks keyboard controls, narrow screens, import restrictions, search, impact, pagination and automated WCAG A/AA rules. It expects the demo and reimports it. Screenshots go to `web/test-results`. Set `PLAYWRIGHT_CHANNEL` to `msedge` for an installed Edge browser.

An optional test uses a normal checkout at `.gitimpact-local/gson` pinned to `e44a74aa314719656369f5f6773fe0d358f8a8cd`. It changes the active snapshot temporarily, then restores the demo.

```powershell
$env:GITIMPACT_TEST_GSON = '1'
npm.cmd --prefix web run test:e2e
Remove-Item Env:GITIMPACT_TEST_GSON
```

See [the tracker](../PROGRESS.md) for the environment, results and remaining live CI check.
