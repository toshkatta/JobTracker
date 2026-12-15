# 01: Write the ADRs and link them from the README

**What to build:** the six ADRs in `../spec.md` under `docs/adr/`, the README's "Design decisions" bullets for them shortened to one sentence and a link, and the agent docs pointing to `docs/adr/`. One commit per ADR, then one for the README and one for the agent docs.

API clients: nothing the server sends changes.

**Blocked by:** none.

**Status:** done

- [x] `docs/adr/0001-ownership-returns-404.md`
- [x] `docs/adr/0002-refresh-token-families.md`
- [x] `docs/adr/0003-browser-refresh-token-in-cookie.md`
- [x] `docs/adr/0004-rate-limits-per-client-address.md`
- [x] `docs/adr/0005-half-open-instant-ranges.md`
- [x] `docs/adr/0006-api-docs-checked-against-responses.md`
- [x] Each ADR's facts checked against the spec or ticket that made the decision and against the code as it is
- [x] README: those decisions' bullets one sentence each with a link; the token-cleanup and CORS/CSRF bullets merged as the spec says; `docs/adr/` in the project structure; every link resolves
- [x] `CLAUDE.md` and `docs/agents/domain.md` send readers to `docs/adr/`

## Comments

Planned on 2026-12-15 on the user's request to proceed on autopilot after the README cleanup; the choice of the six decisions and the README's link format are the agent's, open to the user's review on the plan's pull request.
