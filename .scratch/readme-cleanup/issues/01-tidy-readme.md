# 01: Tidy the README

**What to build:** the README changes in `../spec.md`, each true against `main` as it is when the ticket starts. One commit per item below, so the pull request can be reviewed commit by commit.

API clients: nothing the server sends changes. The README points to Swagger UI for rules it no longer repeats, and Swagger UI already documents them in full.

**Blocked by:** none.

**Status:** ready-for-agent

- [ ] Screenshot: retake `docs/swagger-ui.png` from the running API (dark theme, 1280 wide, top of the page to the end of the Notes group, cut above Schemas); it shows every endpoint `/docs` lists
- [ ] Development section after "Run the tests", holding the post-merge rebuild paragraph, "Running a client's end-to-end tests" and the git hooks paragraph; Option 1 points to it
- [ ] API overview: the `GET /job-applications` row names its query parameters and points to Swagger UI for their rules; the `appliedOn` paragraph becomes one sentence; the public-routes bullet stays
- [ ] Roadmap: tick "Frontend client" and link JobTracker-UI as one web client built on this API; "Companies and roles" becomes "Companies as their own records, shared across a user's job applications"
- [ ] Known limitations: the roles and companies line becomes "A job application's company is free text, so the same company typed two ways counts as two."
- [ ] Project structure lists `GLOSSARY.md` and `docs/openapi.json`; Option 1's prerequisites name `openssl`
- [ ] `docs/agents/issue-tracker.md`: a ticket that adds, removes or renames an endpoint has a task to retake `docs/swagger-ui.png`

## Comments

Decided with the user on 2026-12-15: retake the screenshot rather than remove it, and leave "Design decisions" for the ADR feature that follows.
