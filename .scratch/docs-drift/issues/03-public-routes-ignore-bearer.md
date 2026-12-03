# 03: Public routes ignore the Authorization header

**What to build:** Spring Security's `BearerTokenAuthenticationFilter` reads the `Authorization: Bearer` header on every request, including the public ones (`/api/auth/**`, `/docs/**`, Swagger UI, `/actuator/health/**`). A token that is expired, malformed or tampered with fails there, before the request reaches the controller, and the client gets the access-token 401 from ticket 02.

That breaks the routes a client calls exactly when its access token has expired:

- A browser client that attaches its stale access token to `POST /api/auth/web/refresh` can never refresh, and is logged out.
- `POST /api/auth/login`, `/api/auth/refresh` and the logout routes fail the same way.
- Their docs don't describe this 401 at all: they document `InvalidCredentials`, `InvalidRefreshToken` or `InvalidRefreshCookie`.

A public route doesn't need a token, so it should not look at one:

- The bearer token resolver returns no token for a request to a public path, so the header is ignored there. Every other route resolves the token as before.
- The public paths are listed once and used for both `permitAll` and the resolver, so the two can't drift apart.

**Blocked by:** 02 (Every 401 is problem+json)

**Status:** done

- [x] `POST /api/auth/login` with valid credentials and a tampered `Authorization: Bearer` header returns 200 with tokens.
- [x] `POST /api/auth/web/refresh` with a valid refresh cookie and a tampered `Authorization: Bearer` header returns 200 and a new access token.
- [x] `GET /actuator/health` with a tampered `Authorization: Bearer` header returns 200.
- [x] A protected route with a tampered token still returns the 401 problem (the existing `SecurityApiTest` case).

## Comments

- The README's API overview now says public routes ignore an `Authorization` header, so clients know a stale token on refresh is harmless.
- The public routes' documented 401s (`InvalidCredentials`, `InvalidRefreshToken`, `InvalidRefreshCookie`) are accurate again: the access-token 401 can no longer happen there. `/api/auth/refresh` and the logout routes have no test with a stale header of their own; the same `/api/auth/**` pattern covers them.
