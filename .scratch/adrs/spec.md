# Architecture decision records

Status: ready-for-agent

## Problem Statement

The README's "Design decisions" section holds every decision, from the obvious (Flyway owns the schema) to the ones a reader would otherwise "fix" (another user's **Job Application** answers 404, not 403). Each gets one reason and no alternatives, and the ones that matter most have grown into paragraphs that a portfolio reader skims past. Nothing records which alternatives were rejected, so the next person to propose one has to rediscover why it lost.

## Solution

The decisions that are hard to reverse, surprising without context and the result of a real trade-off move into architecture decision records (ADRs) under `docs/adr/`, in the domain-modeling skill's format: a short paragraph, plus "Considered Options" where the rejected alternatives are worth remembering. Their README bullets shrink to one sentence and a link. The other bullets stay as they are. The agent docs stop saying that the repo has no `docs/adr/`.

## User Stories

1. As a reader of the README, I want each design decision in one line, so that I can skim them all.
2. As a reader who wants the reasoning, I want a link from the line to the full record, so that I can see what was rejected and why.
3. As a future contributor, I want the rejected alternatives written down, so that I don't propose one again without knowing why it lost.
4. As a coding agent, I want the agent docs to send me to `docs/adr/`, so that I read the decisions before changing the code they govern.

## Implementation Decisions

- **Six ADRs**, numbered in the order the decisions were made:
  1. `0001-ownership-returns-404`: another **User**'s **Job Application** answers 404, not 403, and every repository query includes the owner. Rejected: 403, which confirms the id exists.
  2. `0002-refresh-token-families`: single-use **Refresh Tokens** in **Token Families**, **Token Reuse** revoking the whole family, the loser of a race counting as reuse, and expired families deleted whole. Rejected: reusable refresh tokens; deleting each token at its own expiry; keeping rows for an extra grace period.
  3. `0003-browser-refresh-token-in-cookie`: browsers get the **Refresh Token** in an `HttpOnly` cookie scoped to `/api/auth/web`, mobile clients in the body; browsers call same-origin, so there is no CORS configuration, and CSRF protection stays off. Rejected: the body for every client, where any injected script can read a 7-day credential; a cross-origin setup, which would need CORS rules and a cookie that `SameSite=Strict` can't protect.
  4. `0004-rate-limits-per-client-address`: login and registration limited per client address (IPv6 by `/64`), counted in memory. Rejected: per account, which lets anyone lock a **User** out; a shared store, which adds a query per login for a single instance.
  5. `0005-half-open-instant-ranges`: list time ranges take instants with an offset and are half-open. Rejected: bare dates, which force the server to pick where the **User**'s day starts; inclusive ends, which overlap.
  6. `0006-api-docs-checked-against-responses`: every response an integration test receives is validated against the OpenAPI document, and the document is committed and checked for drift. Rejected: trusting the annotations to describe the server, which the `docs-drift` tickets showed they didn't.
- **Facts come from the specs and tickets** that made each decision (`browser-auth`, `rate-limiting`, `token-cleanup`, `list-filters`, `docs-drift`), not from memory; an ADR states nothing the code no longer does.
- **README**: the bullets for those decisions become one sentence each with a link to their ADR. "Expired refresh tokens are deleted a whole family at a time" merges into the refresh token bullet, and "No CORS or CSRF configuration" into the cookie bullet, as their ADRs cover them. "List filters combine by AND…" keeps its AND/OR sentence and links ADR 0005 for the ranges. The project structure lists `docs/adr/`. Every other bullet is unchanged.
- **Agent docs**: `CLAUDE.md` and `docs/agents/domain.md` say decisions live in `docs/adr/`, summarized in the README's "Design decisions", with smaller ones in the specs.
- **Not ADRs**, because they fail the bar (easy to reverse, unsurprising, or without a real alternative): Flyway owning the schema, UUIDv7 keys, stateless access tokens, whitelisted sorting, profiles, the container image, black-box tests, documented errors, the fixed `500` detail, code-point lengths, login not revealing emails. They stay README bullets.

## Testing Decisions

- No code changes, so no new tests and no Maven run; CI runs the usual checks.
- Every README link to an ADR resolves to a file on the branch; checked with a script before the pull request.

## Out of Scope

- Rewriting the README bullets that don't get an ADR.
- ADRs for decisions not yet made, such as companies as their own records.
