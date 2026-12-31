# GitImpact architecture

## Shared analysis

1. JGit reads commit metadata and changed paths along the first-parent chain. The upper bound is 1,000 visited commits.
2. The staged CLI compares the index with HEAD. The PR command compares committed trees from the merge base to the PR head. The dashboard uses a manual selection from the indexed checkout.
3. `CoChangeEngine` applies the same filters, directional frequency, deterministic ranking and evidence limits in each case. The historical evaluation reuses this engine on training history alone.
4. The server imports one snapshot into PostgreSQL. It stores a file inventory, revision metadata, ordered commits and paths. It batches inserts and replaces the snapshot inside a transaction. Read transactions use a consistent snapshot during scoring. History order follows the Git traversal even when timestamps tie.
5. Spring Boot serves the React build and API together on port 8080. The React UI displays returned counts, percentages and supporting commits. Users decide which suggestions warrant changes.

## Local trust boundary

Use trusted checkouts on a single-user machine. The server binds to loopback and has no login screen. Keep it private. The import root defaults to `.gitimpact-local`. The API requires relative directories, verifies real paths and accepts only a checkout with its own Git directory and object storage.

On Windows, [the native launcher](../scripts/gitimpact.ps1) starts PostgreSQL 16 on `127.0.0.1:55432`. An isolated cluster lives in the ignored `.gitimpact-runtime` folder. The launcher verifies the archive checksum before unpacking it, generates random credentials, and encrypts them with Windows DPAPI. [Database setup](../scripts/SetupDatabase.java) creates a separate application role using the JDBC driver packaged in the server JAR. Spring receives only the application credential. The launcher uses the saved process ID and a per-launch identifier when stopping the server.

The optional Compose configuration has its own database volume and development credentials. It mounts the import root read-only at `/imports` and publishes the database on `127.0.0.1:5432`.

Scoring uses paths and commit metadata. Commit subjects and filenames may contain sensitive details. The browser renders them as text. The CLI neutralizes control characters. The pull request workflow checks out the base, fetches head objects, and uses an indented code block in the job summary. The workflow has read-only repository contents permission and no write or comment steps.

## Main endpoints

| Method | Route | Purpose |
| --- | --- | --- |
| GET | `/api/health` | Server liveness |
| GET | `/api/repositories` | Discover local checkout directories |
| POST | `/api/import` | Import a relative path with optional HEAD or full commit ID |
| GET | `/api/snapshot` | Current revision and counts |
| GET | `/api/files?q=test` | Search up to 200 matching paths |
| GET | `/api/commits?offset=0&limit=10` | Page eligible commits and changed paths |
| POST | `/api/impact` | Score an array of selected paths using the shared engine |
