# 02: Rate-limit registration per client address

**What to build:** Registration gets its own per-address count, separate from login's, using the machinery from ticket 01. Past the limit it answers the same `429` as login. This slows the email-enumeration route through the registration `409`, which closes the README's first Known limitation. Decisions are in `../spec.md`.

**Blocked by:** 01 (Rate-limit login per client address)

**Status:** ready-for-agent

- [ ] `app.rate-limit.register.requests` and `.period`, defaults 10 per `PT1H`, with a high limit in `application-test.properties` as for login
- [ ] The interceptor covers `POST /api/auth/register` with the register bucket. The register operation references the shared `TooManyRequests` response
- [ ] README: "Known limitations" replaces the "No rate limiting" bullet with one saying limits are kept in memory, so they reset on restart and each instance counts separately. The rate-limiting "Design decisions" bullet from 01 now covers registration too
- [ ] Tests, in a `RegistrationRateLimitApiTest` with 3 requests per `PT1H`:
  - the 4th registration from one address answers `429` with `Retry-After`, answered the same way as login's (compare the two responses' bodies, per CODING_STANDARDS "the same as")
  - a `409` for a taken email counts toward the limit
  - registering doesn't use up the login count, and logging in doesn't use up the registration count
