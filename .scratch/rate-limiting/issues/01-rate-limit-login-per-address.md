# 01: Rate-limit login per client address

**What to build:** Login and web login share one per-address count. Past the limit, both answer `429 Too Many Requests` with a `problem+json` body and a `Retry-After` header in seconds. This ticket builds the machinery tickets 02 and 03 reuse: settings, buckets, the interceptor, the exception and the documented `429`. Every decision and its reason is in `../spec.md`, "Implementation Decisions".

**Blocked by:** none

**Status:** ready-for-agent

- [ ] Settings: a `@ConfigurationProperties` record for `app.rate-limit.login.requests` and `.period`, defaults 10 per `PT1M` in `application.properties`. `application-test.properties` sets limits no other test class ever reaches
- [ ] Buckets: Bucket4j core (check Maven Central for the current artifact name) with a greedy refill of `requests` per `period`, kept per address in a Caffeine cache that expires a bucket one `period` after its last use and holds a bounded number of addresses (a named constant). An IPv6 address is keyed by its `/64` prefix
- [ ] A `HandlerInterceptor`, registered in `WebConfig` on the login and web login paths only, takes a token per request and throws `TooManyRequestsException` carrying the wait when none is left. `GlobalExceptionHandler` answers `429` `problem+json` with `Retry-After`: the wait in whole seconds, rounded up
- [ ] API docs: a shared `TooManyRequests` response in `OpenApiConfig` (body and `Retry-After` header), referenced with `@ApiResponse(ref = ...)` from both login operations. Probe the real `429` body before writing its example
- [ ] README: a "Design decisions" bullet saying login is limited per address, not per account, so nobody can lock a **User** out with their email
- [ ] Tests, in a new `LoginRateLimitApiTest` with `@TestPropertySource` setting 3 requests per `PT1H`, each test with its own addresses (`request.setRemoteAddr`):
  - the 4th login from one address answers `429` `problem+json` with `Retry-After` between 1 and 3600
  - wrong passwords count toward the limit
  - another address is still served once the first is refused
  - login and web login use up the same count
  - refresh is never refused, even from an address refused at login
  - two IPv6 addresses in one `/64` share a count; one in another `/64` doesn't

## Comments

Written on 2026-12-11 with the spec. Checked while writing it:

- Both login paths are public through the `/api/auth/**` permit rule, so Spring Security never stops them before the interceptor.
- The default limits would break the rest of the suite: the test classes share one Spring context and all their requests come from `127.0.0.1`.
