# Five-minute GitImpact demo

1. Build with mvn -B -ntp clean verify.
2. Generate the deterministic fixture with java -cp cli/target/gitimpact.jar examples/CreateDemo.java .gitimpact-local/demo.
3. Stage only UserController.java and run the CLI. Point out UserService.java at 4/5 and UserControllerTest.java at 3/5 with supporting commits.
4. Start PostgreSQL and the API with docker compose up --build; run the web app with cd web && npm ci && npm run dev. Import a checkout under the configured import root, select the controller and expand evidence.
5. Select UserService.java too and rerun. It disappears because selected inputs are excluded.
6. Close with the pinned evaluate --csv command and the benchmark table. State that co-commits are a proxy, not prevented-bug measurements.

## Release checks

Java and CLI checks are recorded in PROGRESS.md. Web TypeScript, PostgreSQL and browser checks require their runtimes and must be recorded as unverified when unavailable. The workflow is PR-only, read-only, and advisory. It does not push, comment, schedule, or fail the pull request.