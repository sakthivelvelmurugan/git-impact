# 90-second recruiter walkthrough

GitImpact is a Java developer tool that answers a practical review question: when one file changes, which related files are worth checking, and what evidence supports that suggestion?

I show a deterministic fixture where UserController.java recommends UserService.java at 4/5 historical co-changes and UserControllerTest.java at 3/5. I open the same snapshot in the dashboard, expand the supporting commits, then select the service too to show that selected inputs are excluded consistently.

The project is intentionally explainable: it uses no AI or paid API. Its benchmark compares co-change frequency with training-only file popularity across five pinned public repositories: 1,757 trials from 376 held-out commits. The recorded equal-repository mean is 49.99% Hit@5 for co-change frequency versus 42.48% for popularity. These are historical prediction metrics, not claims about prevented bugs.

## Defensible résumé bullets

- Built a Java 21/Picocli/JGit developer tool that produces deterministic, evidence-backed file-impact recommendations from bounded Git history.
- Implemented a Spring Boot, JDBC/PostgreSQL, React/TypeScript, and Docker Compose local dashboard with transactional imports, path containment, multi-file analysis, and expandable commit evidence.
- Evaluated the engine against a training-only popularity baseline on five pinned repositories: 1,757 trials, 49.99% mean Hit@5 versus 42.48%, with losses and limitations retained.

Runtime verification status is documented in PROGRESS.md; unavailable checks are not presented as passing.
