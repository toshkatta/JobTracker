# 01: Commit the OpenAPI document and fail when it drifts

**What to build:** A pull request that changes `/docs` shows the change as a diff of a committed file. Today a change to the published schemas is invisible in review unless someone fetches `/docs` before and after. `text-length/01` predicted that removing `@Size` drops `minLength: 0`, and both the ticket and PR #42 said so; the rebuilt API showed `minLength: 1`, and the claim was only corrected after merging (#43). `ResponseMatchesDocs` checks that responses fit the docs, not that the docs say what a ticket says they do.

Commit the generated document as `docs/openapi.json`. A test generates `/docs` and compares it with the file; any difference fails, naming the command that rewrites it. The rewritten file then goes in the same commit, so the diff shows reviewers, and the developer, exactly what changed for clients.

API clients: the API doesn't change. The repo gains a file a client can generate its types from, and see the history of, without starting the server.

**Blocked by:** none

**Status:** ready-for-agent

- [ ] `docs/openapi.json`: the JSON `/docs` serves, pretty-printed (two-space indent, one property per line) so a change is a readable line diff, with `servers` left out. In tests `servers` is `http://localhost`, and on the Docker API `http://localhost:8081`, so it describes whoever generated it, not the API
- [ ] A test (in `OpenApiDocsTest` or its own class) fetches `ApiPaths.API_DOCS`, drops `servers`, and compares it with the file. On a difference it fails with a message saying to rerun with `-Ddocs.snapshot.update=true`, which writes the file instead and passes
- [ ] The output is stable: two runs without a code change write identical files (check by running the update twice and `git diff --exit-code`). If springdoc's order is not stable, sort what it reorders before writing, and say so in a comment
- [ ] README, "Design decisions", the bullet "The API docs are checked against the server": one sentence saying the document is also committed as `docs/openapi.json` and a test fails when it drifts, so every change to the docs shows in the pull request's diff
- [ ] `docs/agents/testing.md`: one line under "Probing what the server really sends" saying that a change to `/docs` is seen in the diff of `docs/openapi.json` after running with `-Ddocs.snapshot.update=true`, so a ticket's claim about the docs is checked there before the pull request opens
- [ ] Checked by hand: removing a `maxLength` from one `@Schema` fails the test with the update command in its message; running that command rewrites only that line of the file

## Comments

Written on 2026-12-12 in the retro of `text-length/01`, where the developer chose a committed snapshot over relying on a probe before every docs claim: the snapshot shows the change whether or not anyone remembers to look.
