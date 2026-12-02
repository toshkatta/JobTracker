# 02: Web login sets the refresh cookie

**What to build:** A browser client can log in with `POST /api/auth/web/login`. It takes the same body as the existing login and gets back only `{ accessToken, tokenType, expiresIn }`. The refresh token arrives in a `refresh_token` cookie that page scripts cannot read. Wrong credentials behave exactly as on the existing login. The existing mobile login is untouched. Token issuing stays in the shared auth service, and only the cookie handling is browser-specific.

Cookie contract: `HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth/web`, and `Max-Age` equal to the configured refresh TTL. The web response is its own response type without a refresh token field, so the API docs show exactly what browsers receive.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] Web login with valid credentials returns 200, with an access token, a token type and an expiry in the body, and no refresh token field.
- [ ] The response sets the `refresh_token` cookie with every attribute above. An integration test checks each attribute.
- [ ] The returned access token works on a protected endpoint.
- [ ] Wrong credentials return the same 401 `problem+json` as the existing login, and set no cookie.
- [ ] A validation failure returns 400 with field errors, as on the existing login.
- [ ] The endpoint appears in the OpenAPI document under the auth tag, documenting the `Set-Cookie` response header. The OpenAPI docs test checks that the path is present.
- [ ] The README API overview lists the endpoint. Its Design decisions explain why browsers get the refresh token in an `HttpOnly` cookie while mobile clients get it in the body, and why there is no CORS or CSRF configuration (same-origin, `SameSite=Strict`, cookie scoped to the web auth path).
