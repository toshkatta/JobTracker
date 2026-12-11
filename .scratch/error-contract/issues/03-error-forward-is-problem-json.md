# 03: An error the container forwards to /error is problem+json too

**What to build:** When an error happens outside Spring MVC, the servlet container forwards the request to `/error`. That covers an exception thrown in a filter and a `sendError` from Spring Security's firewall. Spring Boot's `BasicErrorController` answers it with its default body, `{"timestamp", "status", "error", "path"}` as `application/json`. The README says "every error (including 401) as an RFC 9457 `application/problem+json` response", and the docs promise problem+json for every documented status, the 400 and the 500 included. A client generating types from the docs (JobTracker-UI uses openapi-typescript) is told a shape this answer doesn't have. `/error` should answer problem+json, the same way `GlobalExceptionHandler` does.

Probed on 2026-12-11 against a real server (`@SpringBootTest(webEnvironment = RANDOM_PORT)`), with ticket 02's `ERROR` dispatch permit in place:

| Request | Answer |
|---|---|
| `POST /api/auth/login;x=1` (a `;` in the path) | 400, Boot's default JSON |
| `GET /api/users/me;x=1` with a valid token | 400, Boot's default JSON |
| `GET /api/job-applications//x` with a valid token (a double slash) | 400, Boot's default JSON |
| `POST /api/auth/%2e%2e/auth/login` (an encoded `..`) | 400, Boot's default JSON |
| a test-only filter throws, public and protected route | 500, Boot's default JSON (ticket 02's Comments) |
| `GET /api/job-applications/a%2Fb` with a valid token (an encoded slash) | 400, an **HTML** page from Tomcat itself |

Spring Security's `StrictHttpFirewall` rejects the first four before any controller runs. Before ticket 02, the public ones answered 401 "Authentication failed".

The encoded slash is rejected by Tomcat before the request reaches the application, so no Spring code sees it. It is out of scope here: record it in the README's "Known limitations".

**Blocked by:** 02 (An unexpected error answers 500, not "Authentication failed")

**Status:** ready-for-agent

- [ ] `/error` answers `application/problem+json` with `title`, `status` and `detail`, keeping the status the container forwarded. A 500 has the same body as `GlobalExceptionHandler`'s ("Internal Server Error" / "An unexpected error occurred"). Any other status uses its HTTP reason phrase as `title` (like Spring's own titles, ticket 01) and a fixed `detail` that names nothing internal: not the exception message, not the servlet's error message. Agree the wording before implementing. The body has no `timestamp`, `path`, `error`, `trace` or `instance`
- [ ] A 400 from the firewall matches the documented `BadRequestProblem` (its title enum already has "Bad Request"), and a 500 matches `InternalServerErrorProblem`
- [ ] The exception, if any, is logged at ERROR for a 500, once: Tomcat or Boot may already log it, so check what the log shows before adding a line
- [ ] README: "Known limitations" gains the encoded-slash 400, which Tomcat answers with HTML before the application sees the request
- [ ] Tests, in `UnexpectedErrorApiTest` (it already runs a real server and has the throwing filter):
  - the filter-thrown 500 on a public and a protected route gets the 500 problem body (today they check only the status)
  - a firewall-rejected request (`;` in the path) on a public route gets a 400 problem+json
  - MockMvc never forwards to `/error`, so these requests don't pass `ResponseMatchesDocs`. Check each body against the expected literals.

## Comments

Found while reviewing ticket 02, on 2026-12-11. The user agreed it should be its own ticket: it covers the 400 as well as the 500, so it is broader than 02.

Two likely ways to build it: an `ErrorController` of our own mapped to `/error` (Boot then backs off its `BasicErrorController`), or a custom `ErrorAttributes`. Only the first changes the content type, so it is the likely one. Check which with a probe.
