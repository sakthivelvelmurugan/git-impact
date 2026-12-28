# GitImpact architecture

GitImpact keeps one recommendation contract across local checks, the dashboard, evaluation, and pull-request review.

## Data flow

1. JGit reads a bounded first-parent history and produces an immutable History snapshot.
2. CoChangeEngine applies path eligibility, minimum support, directional frequency, deterministic ranking, and evidence limits.
3. The CLI reads staged changes or an explicit PR path list.
4. The server imports only metadata and changed paths into PostgreSQL; the API reconstructs the same snapshot and calls the same engine.
5. The React dashboard renders the report and supporting commits without interpreting or rewriting scores.

The V1 server is deliberately local and single-user. GITIMPACT_IMPORT_ROOT is the trust boundary. Imports resolve real paths and reject traversal and symlink escapes. Refreshes are transactional, so parsing or validation failures do not replace the last committed snapshot.

## Security decisions

- No file bodies are read for scoring.
- No AI, paid API, background worker, remote clone, account system, or live PR comments are required.
- The workflow has contents: read, runs only on pull requests, builds the trusted base revision, and treats PR text as untrusted output.
- Recommendations are advisory evidence, not claims that a file is required.
