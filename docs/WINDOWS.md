# GitImpact for Windows x64

Extract the entire ZIP to a writable folder. Use Windows PowerShell with JDK 21 on your PATH and the Windows tar utility. The packaged JARs and React build are ready to use. The first start needs an internet connection for a checksum-verified PostgreSQL package from Maven Central. No system service is installed.

## Run

Open PowerShell in the extracted folder and run the following command.

```powershell
.\scripts\gitimpact.ps1 start
```

Open [the dashboard](http://127.0.0.1:8080/). Choose **Import repository → demo → Import snapshot**. The example shows the service changing with the controller in 4 of 5 commits and the test in 3 of 5. Expand a suggestion for evidence. These frequencies are advisory.

To check another trusted local checkout, put it under `.gitimpact-local`, or set `$env:GITIMPACT_IMPORT_ROOT` to a parent directory of trusted repositories before startup. Use a relative path in the import dialog. An import replaces the previous snapshot.

The API and PostgreSQL bind to IPv4 loopback on ports 8080 and 55432. Run only one copy at a time. The ignored `.gitimpact-runtime` folder holds the private database, logs and credentials encrypted for your Windows account. Keep this folder private.

## Stop or check status

```powershell
.\scripts\gitimpact.ps1 status
.\scripts\gitimpact.ps1 stop
```

The database persists across restarts. Use `start` again to resume. The `-Build` option requires the full source repository.

## Run just the CLI

The standalone CLI uses Java 21 and works offline, even with the dashboard stopped. The first command below uses the demo created by the launcher. The second checks another working tree.

```powershell
java -jar cli/target/gitimpact.jar check --repo .gitimpact-local/demo
java -jar cli/target/gitimpact.jar check --repo "D:\path\to\your-project"
```

The benchmark CSV includes five pinned repositories and both the co-change and file popularity results.
