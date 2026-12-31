# Troubleshooting

## The dashboard does not open

For the native Windows setup, run `.\scripts\gitimpact.ps1 status` from the project root. Check `.gitimpact-runtime\server.log`, `server.err.log` and `postgres.log`. Ports 55432 and 8080 need to be available before startup. If the installed code changed, run `.\scripts\gitimpact.ps1 stop` followed by `.\scripts\gitimpact.ps1 start -Build`. Use the same Windows account that initialized the database. Keep its database and encrypted credential files together.

## Optional Compose setup

Start Docker Desktop. From the project root, run `docker compose ps` and `docker compose logs --tail=50 server postgres`. Check that ports 8080 and 5432 are available. Once PostgreSQL is healthy, allow a few seconds for Spring Boot to start. Open [the health endpoint](http://127.0.0.1:8080/api/health) and [the dashboard](http://127.0.0.1:8080/).

If a JAR or `web/dist` is missing, follow the [build steps](../README.md#run-locally). The Docker image copies both outputs. After edits, rebuild the affected outputs and run `docker compose up -d --build --wait`. For frontend development, keep the API running and use `npm.cmd --prefix web run dev`. Vite proxies API requests from port 5173 to 8080.

## No repositories appear

The default import root is `.gitimpact-local`. Create the [demo](../README.md#open-the-dashboard), or set `$env:GITIMPACT_IMPORT_ROOT` to a dedicated parent of trusted checkouts and restart the server. Import a relative directory such as `demo`, or use `.` when the root is a repository. The picker shows up to 200 immediate children. Enter deeper directories manually.

Only standalone Git checkouts with a local `.git` directory are supported. Use the evaluation CLI for bare repositories. Avoid linked worktrees, shared Git object stores, symlink escapes and shallow clones. On failure the previous snapshot remains available. A successful import replaces it. Use **Refresh** to reimport HEAD after commits.

## The results differ from the CLI

The CLI checks staged paths. The dashboard analyzes the selected paths at an imported revision. Compare both the revision and path list. Newly staged files may be absent from the snapshot. An empty report may reflect insufficient history, ignored paths or no surviving companions. Continue normal code review.

## The PR report is empty

Fetch both complete histories. Ensure the base revision already includes the CLI and workflow. The workflow runs on pull request events, uses read-only content access and publishes a job summary. The command uses history through the merge base. See the [local test](DEMO.md#verify-locally) before using it on GitHub.
