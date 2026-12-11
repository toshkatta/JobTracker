# Rate limiting

Status: done

## Problem Statement

Nothing limits how often anyone can call login or registration. An attacker can try passwords against a **User**'s account as fast as the server answers, and the Argon2id check only slows each attempt, never the number of attempts. Registration answers `409` for an email that already has an account, so a script can also check any number of emails for accounts. The README lists both under Known limitations.

## Solution

Login and registration count requests per client address. Past a configured limit, the server answers `429 Too Many Requests` with a `problem+json` body and a `Retry-After` header that says how many seconds to wait. Login and web login share one count, because they check the same password. Registration has its own count and its own limit.

Behind a reverse proxy the server sees the proxy's address on every request, so it reads the client's address from the proxy's `X-Forwarded-For` instead, trusting the header only from a proxy on a private network.

## User Stories

1. As a **User**, I want repeated password guesses against my account slowed to a few per minute from any one address, so that guessing my password is impractical.
2. As a **User**, I want to log in normally, including after a few typos, so that the limit never gets in my way.
3. As a **User** behind a shared address (an office or a campus network), I want my logins limited by address rather than by account, so that an attacker can't lock me out of my own account by failing logins with my email.
4. As a client developer, I want a refused request to say how long to wait, in a `Retry-After` header, so that the app can show "try again in N seconds" and retry at the right moment.
5. As a client developer, I want the `429` documented on each limited operation in the API docs, with its body and header, so that generated client types include it.
6. As a client developer, I want refresh and logout never limited, so that many open tabs refreshing at once are never refused.
7. As an operator, I want the limits in configuration, so that a deployment can tune them without a code change.
8. As an operator running the app behind a reverse proxy, I want each client counted separately, so that one busy client can't use up everyone's limit.
9. As a maintainer, I want the README to explain what is limited, by what, and why not per account, so that the next reader doesn't "fix" it into a lockout.

## Implementation Decisions

- **What is limited**: `POST /api/auth/login` and `POST /api/auth/web/login` share one count. `POST /api/auth/register` has its own. Refresh, web refresh, logout and web logout are not limited: a refresh token is 256 random bits, so guessing one is hopeless, and browsers refresh from every tab.
- **Every request counts**, successful or not, valid body or not. Counting only failures would leave a correct-password response to tell an attacker whether their guess was right while the count is exhausted.
- **Keyed by client address, not by account.** A per-account limit lets anyone lock a **User** out by failing logins with their email (story 3). Per address, the attacker only locks out themselves. An IPv6 address counts by its `/64` prefix, because one machine usually holds a whole `/64` and could otherwise rotate addresses to get a fresh count each time.
- **Token bucket**: each address has a bucket of `requests` tokens that refills at `requests` per `period`, spread evenly (Bucket4j's greedy refill). A request takes one token; with none left the request is refused, and `Retry-After` is the seconds until the next token, rounded up.
- **Defaults**: login 10 requests per minute, registration 10 per hour, under `app.rate-limit.login.*` and `app.rate-limit.register.*` (`requests`, `period`) in a `@ConfigurationProperties` record. A developer's git-ignored `.env` may raise both `requests` on their own machine through `LOGIN_RATE_LIMIT` and `REGISTER_RATE_LIMIT` (placeholders with the strict defaults in `application.properties`, commented-out lines in `.env.example`, ticket 04), so a client's end-to-end tests against a local server aren't refused. Compose hands `.env` to the app container, so this works in Docker as well as from source. The defaults stay strict rather than relaxed with strict values in the `prod` profile, so running from source without a profile is never unprotected.
- **In memory**: buckets live in a Caffeine cache that drops a bucket after one idle `period`, by which time it is full again, and holds at most a fixed number of addresses. The app runs as one instance (`docker-compose.yaml`), so a shared store such as Postgres would add a query to every login for no gain. Limits reset on restart and each instance counts separately; the README records that as a limitation.
- **The 429**: a `HandlerInterceptor` registered in `WebConfig` on the limited paths throws a `TooManyRequestsException` carrying the wait, and `GlobalExceptionHandler` turns it into `429` `problem+json` with `Retry-After`. It runs after routing and before the body is read, so a malformed body still counts. The OpenAPI document gets one shared `TooManyRequests` response, with the `Retry-After` header, referenced from each limited operation.
- **Client address behind a proxy**: `server.forward-headers-strategy=native`. Probed on 2026-12-11 with a real server: without it the app sees `127.0.0.1` whatever `X-Forwarded-For` says; with it, a request from a loopback peer carrying `X-Forwarded-For: 10.0.0.5, 203.0.113.7` or `203.0.113.9, 203.0.113.7` is seen as `203.0.113.7`, the rightmost address that isn't itself a trusted proxy, so entries a client prepends are ignored. Tomcat trusts the header only from a peer in its internal-proxies list, by default private and loopback ranges (its documented default; the probe could only send from loopback), so a client connecting directly from a public address can't forge its address. One on a private network, such as another container beside the app, counts as a trusted proxy and can.

## Testing Decisions

- One seam, the HTTP API, as in the other `AbstractIntegrationTest` classes. MockMvc sets each request's client address with `.with(request -> { request.setRemoteAddr(...); return request; })`, and each test uses its own addresses, so tests sharing a Spring context never share a bucket.
- `application-test.properties` sets limits high enough that no other test class ever hits them. The rate-limit test classes set small ones with `@TestPropertySource` (3 requests per hour, so no token refills during a test).
- Login: after 3 requests from one address, the 4th gets `429` with a `Retry-After` of at least 1 second and no more than the period; wrong passwords count; another address is still served; web login and login share the count; refresh is never refused.
- Registration: its own count, separate from login's.
- IPv6: two addresses in one `/64` share a bucket; an address in another `/64` doesn't.
- Behind a proxy: a real server (as in `UnexpectedErrorApiTest`), because MockMvc has no servlet container and never reads `X-Forwarded-For`.
- `ResponseMatchesDocs` checks every `429` against the docs.

## Out of Scope

- Per-account limits and account lockout (story 3 says why).
- A shared store for buckets across several instances.
- Limiting other endpoints, authenticated ones included.
- Email verification, the other fix for email enumeration.
- How JobTracker-UI shows a `429`. It belongs to the UI repo.

## Further Notes

- `forward-headers-strategy=native` also makes Tomcat honour `X-Forwarded-Proto` and `X-Forwarded-Host` from a trusted proxy, so absolute URLs the app builds (the server URL in the OpenAPI document) use the public address. Ticket 03 checks that `OpenApiDocsTest` still passes.
- A proxy on a public address isn't in Tomcat's default internal-proxies list; such a deployment sets `server.tomcat.remoteip.internal-proxies`. The README says so.
