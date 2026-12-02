# 01: Show the signed-in User

**What to build:** A client can ask who is signed in. `GET /api/users/me` with a valid Bearer token returns the **User** the token belongs to: their id and email, in the same shape as the registration response. A client uses it to show "Signed in as …" and as a session check on startup. Without a token, or with an invalid or expired one, the response is 401. If the token is valid but its **User** no longer exists, the response is also 401 `problem+json` (titled "Authentication failed", like the other auth failures), never 404, so the client goes back to the login screen.

The shared user response's field descriptions currently assume registration ("Id of the new account", "The registered email"). Reword them so they read correctly for both uses. The endpoint gets its own "Users" tag in the API docs, ordered after Authentication. The controller stays HTTP-only; the lookup by the token's **User** id is read-only.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] With a valid token, the endpoint returns 200 with the caller's id and their lowercased registered email.
- [ ] Two different **Users** each get only themselves.
- [ ] Without a token, the endpoint returns 401.
- [ ] With a tampered token, the endpoint returns 401.
- [ ] A valid token whose **User** no longer exists gets 401 `problem+json`, not 404. This is implemented but not tested, because no HTTP path can delete a **User** yet and the tests stay black-box.
- [ ] The user response's field descriptions no longer mention "new" or "registered".
- [ ] The OpenAPI document has the path under a "Users" tag, placed after Authentication, and references the shared 401 response. The OpenAPI docs tests check the path and the tag order.
- [ ] The README API overview lists the endpoint.
