# README cleanup

Status: ready-for-agent

## Problem Statement

The README has grown a sentence with every ticket. Its first screen is mostly a Swagger UI screenshot taken on 2026-11-24, which shows 12 of today's 16 endpoints, so it contradicts the README's own table. Notes on the developer's own workflow (the post-merge rebuild, raising rate limits for end-to-end tests, the git hooks) sit between starting the API and using it. The API overview repeats rules that Swagger UI already documents in full. The roadmap still lists a frontend client that exists, and "Companies and roles" names an idea that has been dropped. The project structure leaves out files that matter.

## Solution

Tidy the README so a newcomer reads clone → run → try it, and every statement in it is true today. Retake the screenshot, move the developer's workflow into its own section, point the API overview to Swagger UI for the fine rules, and correct the roadmap, the limitations and the project structure. Add a convention so that a ticket that changes the endpoints also retakes the screenshot.

## User Stories

1. As a reader skimming the repository, I want the screenshot to show the API as it is today, so that the picture and the table agree.
2. As a newcomer, I want "Getting started" to cover only running and trying the API, so that I reach a working request quickly.
3. As a contributor, I want the hooks, the auto-rebuild and the rate-limit override in one "Development" section, so that I find them together.
4. As a client developer, I want the README to name the list filters and send me to Swagger UI for their exact rules, so that there is one full source of truth.
5. As a reader, I want the roadmap and the known limitations to describe the project as it is, so that I can trust them.
6. As a reader, I want the web client linked, so that I can see a client built on this API.

## Implementation Decisions

- **Screenshot**: retake `docs/swagger-ui.png` from the running API, dark theme, 1280 wide, from the top of the page to the end of the Notes group, cut above Schemas. It stays at the top of the README.
- **Development section**: a new section after "Run the tests" takes the post-merge rebuild paragraph (now under Option 1), "Running a client's end-to-end tests" and the git hooks paragraph. Option 1 keeps a one-line pointer to it.
- **API overview**: the `GET /job-applications` row names its query parameters and points to Swagger UI for their rules. The `appliedOn` paragraph under "Try it" becomes one sentence. The bullet on public routes ignoring `Authorization` stays: it explains behavior a client would otherwise find surprising.
- **Roadmap**: "Frontend client" is ticked and links JobTracker-UI as one web client built on this API, not as the client. "Companies and roles" becomes "Companies as their own records, shared across a user's job applications". Roles are dropped: the idea of employee and employer users is abandoned.
- **Known limitations**: "No roles or companies yet; every account is a regular user" becomes "A job application's company is free text, so the same company typed two ways counts as two."
- **Small fixes**: the project structure lists `GLOSSARY.md` and `docs/openapi.json`; Option 1's prerequisites name `openssl`, which generates the secret.
- **Convention**: `docs/agents/issue-tracker.md` gains a line: a ticket that adds, removes or renames an endpoint has a task to retake `docs/swagger-ui.png`.

## Testing Decisions

- No code changes, so no new tests. CI on the pull request runs the usual checks; `docs/openapi.json` is untouched.
- Every command and URL the README keeps or moves still works; the reviewer reads the rendered README on the branch.

## Out of Scope

- **Design decisions** stay unchanged. Turning the ones that are hard to reverse into ADRs under `docs/adr/` is the next feature, `.scratch/adrs/`, which will also shorten their README bullets.
- Companies as their own records: future work, not planned yet, and not a glossary term until it is built.
- New glossary terms.
