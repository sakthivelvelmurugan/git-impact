# Troubleshooting

## API does not start

Run docker compose up --build from the repository root. Check that port 5432 is free and that PostgreSQL is healthy before opening the web app. To use another database, set DB_URL, DB_USER, and DB_PASSWORD.

## Import is rejected

The server accepts only an existing Git checkout below GITIMPACT_IMPORT_ROOT. Set that variable to a parent directory and pass a path inside it. Symlinks that resolve outside the root are rejected intentionally.

## Empty report

An empty report can mean no staged files, no qualifying history, insufficient joint support, ignored paths, or no companion still present at the selected revision. It never proves the change is complete.

## Dashboard cannot reach the API

Start the API on port 8080 and the Vite app on port 5173. The Vite development proxy forwards /api requests to the local API. Refresh the browser after importing a snapshot.

## CI workflow behavior

The workflow is advisory and PR-only. It uses the merge base as the history cutoff, builds the trusted base revision, and continues after tool failures so recommendations cannot block a pull request. It does not push, comment, schedule, or use secrets.
