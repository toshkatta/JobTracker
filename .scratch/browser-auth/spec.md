# Browser auth

Status: ready-for-agent

## Problem Statement

Login and refresh return the refresh token in the response body. Mobile clients keep it in secure storage, but a browser app has nowhere to keep it except somewhere JavaScript can read, so any injected script can steal a 7-day credential. The planned frontend client cannot log in safely.

Browser clients also refresh far more often than mobile ones: on every page load and in every open tab. Rotation today reads the token, checks whether it is revoked, then revokes it in memory. Two refreshes with the same token can both pass the check, so both succeed. Or, depending on timing, the loser is treated as a stolen token and the whole login session is revoked, logging the **User** out for no reason. The README already lists this race under Known limitations.

## Solution

A browser variant of login, refresh and logout that delivers the refresh token in an `HttpOnly` cookie, which scripts cannot read. The access token is still returned in the body and held in memory by the browser app. The existing body-based endpoints keep serving mobile clients unchanged.

Rotation becomes atomic. Of any number of concurrent refreshes with the same token, exactly one wins. Any other presentation of a used token is treated as reuse and revokes the token's family, as it does today.

## User Stories

1. As a **User** of the browser app, I want my refresh token kept where page scripts cannot read it, so that an injected script cannot steal my session.
2. As a **User** of the browser app, I want to stay logged in across page reloads, so that I don't have to type my password every time I open the app.
3. As a **User** of the browser app, I want to stay logged in with several tabs open at once, so that opening a second tab does not log me out.
4. As a **User** of the browser app, I want logging out to end my session on the server, so that someone at the same computer cannot resume it.
5. As a **User** of the browser app, I want logout to succeed even if my session had already expired, so that the logout button never shows an error.
6. As a **User**, I want a stolen refresh token that is replayed after I have used it to revoke my whole session, so that the thief is locked out.
7. As a **User**, I want two near-simultaneous refreshes from my own client not to be mistaken for theft, so that I am not logged out randomly.
8. As a **User**, I want an expired refresh token simply rejected, so that coming back after a week asks me to log in without any other side effect.
9. As a mobile client developer, I want the existing login, refresh and logout endpoints to behave exactly as before, so that the mobile app needs no changes.
10. As a browser client developer, I want web login to accept the same body as the existing login, so that I don't have to learn a second request shape.
11. As a browser client developer, I want web login and web refresh to return the access token, its type and its lifetime in the body, so that I can attach it to API calls and schedule the next refresh.
12. As a browser client developer, I want web responses never to contain the refresh token, so that it never reaches JavaScript by accident.
13. As a browser client developer, I want web refresh and web logout to take no request body, so that I only need to make a same-origin request and the browser sends the cookie.
14. As a browser client developer, I want a missing or invalid cookie on web refresh to return 401 `problem+json` and clear the cookie, so that my app can send the user to the login screen and no stale cookie stays behind.
15. As a browser client developer, I want web logout to always return 204, so that I can ignore its result.
16. As a browser client developer, I want the cookie scoped to the web auth path only, so that it is not sent with every API request.
17. As a browser client developer, I want the cookie to work on `http://localhost` during development, so that I don't need TLS or a dev-only flag locally.
18. As a browser client developer, I want the new endpoints and their `Set-Cookie` header documented in Swagger UI, so that I can build against them without reading the server code.
19. As a maintainer, I want the README to explain why browsers and mobile clients get refresh tokens differently, so that the next reader doesn't "simplify" it back into one flow.
20. As a maintainer, I want the concurrent-refresh limitation gone from the README, because it no longer applies.

## Implementation Decisions

- **Endpoints**: `POST /api/auth/web/login`, `POST /api/auth/web/refresh` and `POST /api/auth/web/logout`. They share `AuthService` with the existing auth endpoints, and only HTTP concerns (reading and writing the cookie) differ. They sit under the auth tag in OpenAPI and are already public through the existing `/api/auth/**` permit rule.
- **Cookie contract**: name `refresh_token`; attributes `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth/web`, and `Max-Age` equal to the configured refresh TTL. Clearing it means the same name and path with `Max-Age=0`. There is no dev-only toggle for `Secure`: browsers accept `Secure` cookies on `http://localhost`.
- **Web response shape**: `{ accessToken, tokenType, expiresIn }`, with no `refreshToken` field. It is a separate response record from the existing token response, so the OpenAPI document shows exactly what each variant returns.
- **web/login**: same body and validation as login, and the same 401 for wrong credentials. On success it sets the cookie.
- **web/refresh**: no body. It reads the cookie and rotates through the same service as refresh, then sets the new cookie. If the cookie is missing, unknown, expired or reused, the response is 401 with the existing invalid-refresh-token `problem+json` and a cookie-clearing header. Reuse also revokes the family, as on the mobile endpoint.
- **web/logout**: no body. If the cookie is present it revokes the cookie's family. It always clears the cookie and always returns 204.
- **Atomic rotation**: the "is it revoked?" check followed by an in-memory revoke is replaced by one conditional update: revoke the token with this hash only if it is not yet revoked, and report how many rows changed. The order of checks:
  1. Look the token up by hash. If there is none, reject.
  2. If it is already revoked, treat it as reuse: revoke the family and reject.
  3. If it has expired, reject, and do not count it as reuse.
  4. Run the conditional revoke. If it changes 0 rows, another request won the race; treat it as reuse: revoke the family and reject.
  5. Otherwise, issue the next token in the same family.

  The rejection stays `InvalidRefreshTokenException`, and refresh keeps its "no rollback for invalid refresh token" transaction rule, so a family revocation persists even though the request fails.
- **"Loser is reuse" is deliberate**: in a real race between two tabs, the losing tab's refresh revokes the family, so that tab, and every other, has to log in again. This is the accepted cost of strict single-use tokens. Browser clients are expected to coordinate refreshes across tabs (for example with a lock or a broadcast channel) so a real race is rare. This spec prevents a *double success*, which is the security bug. It does not make the race free.
- **No CORS configuration**: browser clients call the API same-origin, through a reverse proxy or dev-server proxy. That is what makes `SameSite=Strict` workable.
- **CSRF stays disabled**: the cookie is sent only to `/api/auth/web/*` and only same-site, and all it can do is refresh (the response is unreadable cross-origin) or log out.
- **README**: the API overview gains the three endpoints. Design decisions gains a paragraph on why browser and mobile clients get refresh tokens differently. Known limitations loses the concurrent-refresh bullet. Separately, the "public demo" wording in Known limitations and in the prod properties comment is removed: there is no public demo.

## Testing Decisions

- One seam, the HTTP API: the existing MockMvc integration tests against a Testcontainers PostgreSQL, through the full security filter chain (`AbstractIntegrationTest`). The tests assert status codes, bodies and `Set-Cookie` headers, never repository state or service internals.
- Test-local DTOs stay separate from production ones, as the existing tests do. The web token body gets its own test record, so a stray `refreshToken` field is caught.
- **Concurrent rotation**: two threads fire the mobile refresh with the same token at the same moment (released together by a latch). Assert that exactly one gets 200 and the other gets 401. Then assert that the winner's new refresh token is also rejected, which proves the family was revoked.
- **Web login**: the `Set-Cookie` header carries every attribute (`HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth/web`, `Max-Age` = refresh TTL), and the body has no refresh token.
- **Web refresh**: refreshing with the cookie returns 200 and a different cookie value, and the new access token works on a protected endpoint. Replaying the old cookie value returns 401, and afterwards the newest cookie is also rejected (family revoked). With no cookie, the response is 401 `problem+json` with a clearing cookie.
- **Web logout**: returns 204 and a clearing cookie, and a later refresh with the old cookie fails. Logout without a cookie still returns 204.
- **Mobile endpoints**: the existing `AuthApiTest` cases pass unchanged, which is the regression guard for story 9.
- **OpenAPI**: extend `OpenApiDocsTest` to check that the three web paths appear in the document.
- Prior art: `AuthApiTest` (refresh, reuse and logout flows), `OpenApiDocsTest`, `SecurityApiTest`.

## Out of Scope

- Any change to the mobile login, refresh or logout endpoints.
- CORS configuration and cross-origin browser clients.
- Cleaning up expired refresh tokens.
- Revoking access tokens before they expire.
- Cross-tab refresh coordination in the browser client. It belongs to the UI repo.
- Turning security-filter 401s into `problem+json`.

## Further Notes

- The conditional update relies on PostgreSQL's row locking under READ COMMITTED. The second updater waits for the first to commit, then re-checks "not yet revoked" and changes 0 rows. No explicit locking or isolation change is needed.
