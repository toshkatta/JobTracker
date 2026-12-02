# 03: Web refresh from the cookie

**What to build:** A browser client stays logged in across reloads and tabs. It calls `POST /api/auth/web/refresh` with no body. The browser sends the `refresh_token` cookie, and the client gets a fresh access token in the body (same shape as web login) and a rotated cookie. A missing, unknown, expired or reused cookie returns 401 `problem+json` and clears the cookie, so the client can send the **User** to the login screen. A reused cookie also revokes the whole family, exactly as on the existing refresh. Rotation goes through the same shared service as the existing refresh, so it is atomic (01).

**Blocked by:** 01 (Atomic refresh token rotation), 02 (Web login sets the refresh cookie)

**Status:** ready-for-agent

- [ ] Refreshing with the cookie from web login returns 200 and the web token body without a refresh token. It sets a new `refresh_token` cookie whose value differs from the old one, with the same attributes as on login.
- [ ] The new access token works on a protected endpoint.
- [ ] Replaying the old cookie value returns 401, and afterwards the newest cookie is rejected too (family revoked).
- [ ] A refresh with no cookie returns 401 `problem+json` and a cookie-clearing header (same name and path, `Max-Age=0`).
- [ ] An unknown cookie value returns 401 and clears the cookie.
- [ ] The endpoint appears in the OpenAPI document under the auth tag, with its `Set-Cookie` header and 401 response. The OpenAPI docs test checks that the path is present.
- [ ] The README API overview lists the endpoint.
