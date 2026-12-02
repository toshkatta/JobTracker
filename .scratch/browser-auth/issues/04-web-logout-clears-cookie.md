# 04: Web logout clears the cookie

**What to build:** A browser client logs the **User** out with `POST /api/auth/web/logout` and no body. If the `refresh_token` cookie is present, its whole family is revoked on the server. The cookie is always cleared, and the response is always 204, even without a cookie or with an unknown one, so the logout button never shows an error. The revocation goes through the same shared service as the existing logout.

**Blocked by:** 02 (Web login sets the refresh cookie)

**Status:** ready-for-agent

- [ ] Logout with the cookie from web login returns 204 and a cookie-clearing header (same name and path, `Max-Age=0`).
- [ ] After logout, a refresh with the old cookie value is rejected with 401. Before ticket 03 lands, check this through the existing body-based refresh, using the raw token value taken from the login cookie.
- [ ] Logout without a cookie returns 204 and still clears the cookie.
- [ ] Logout with an unknown cookie value returns 204.
- [ ] The endpoint appears in the OpenAPI document under the auth tag, with its `Set-Cookie` header. The OpenAPI docs test checks that the path is present.
- [ ] The README API overview lists the endpoint.
