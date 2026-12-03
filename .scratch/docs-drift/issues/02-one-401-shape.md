# 02: Every 401 is problem+json

**What to build:** A protected route answers 401 in two shapes today:

- **Missing, malformed, invalid or expired access token.** Spring Security's default `BearerTokenAuthenticationEntryPoint` rejects it before the request reaches the app. It sends a `WWW-Authenticate` challenge and an empty body.
- **Valid token whose **User** no longer exists** (only `GET /api/users/me` loads the **User**). `GlobalExceptionHandler` answers with a problem+json body titled "Authentication failed", like a failed login.

A client treats both the same way: the session is dead, so it goes back to the login screen. The two shapes exist only because of where each one is produced. They force a second shared docs response (`UnauthorizedOrUserMissing`, from ticket 01) and an exception in `ResponseMatchesDocs` that lets an empty body pass when the response carries a challenge. The README also lists the empty body under _Known limitations_.

Make the token 401 problem+json too:

- A custom authentication entry point delegates to Spring's bearer entry point, which sets the 401 status and the `WWW-Authenticate` header. It then writes a problem body: title `Authentication failed`, status `401`, detail `Missing, invalid or expired access token`. The detail is fixed. Spring's error description can include JWT parser internals ("An error occurred while attempting to decode the Jwt: …"), so it stays in the header only, as it does today.
- The header is unchanged: a Bearer challenge with a `resource_metadata` URL, plus `error="invalid_token"` and a description when a bad token was sent.
- The deleted-**User** 401 stays as it is: problem+json, no `WWW-Authenticate`. Adding a challenge to it is out of scope.

Docs:

- The shared `Unauthorized` response gets the `Problem` schema and keeps the `WWW-Authenticate` header, which is described as sent when the token is missing or invalid. Its description mentions that on `/users/me` a valid token whose **User** no longer exists gets the same body, without the header.
- `UnauthorizedOrUserMissing` is removed, and `/users/me` refers to `Unauthorized` again.
- `ResponseMatchesDocs` drops the empty-body-with-challenge exception, so every 401 body is checked against the `Problem` schema.
- The README's _Known limitations_ line about the empty 401 body is removed.

**Blocked by:** 01 (Specs, tickets, README and API docs match the code)

**Status:** done

- [x] A protected route called without a token returns 401 `application/problem+json` with the detail above and a Bearer `WWW-Authenticate` challenge, titled the same as a failed login's 401.
- [x] With a tampered token, the 401 has the same body as without a token, and a `WWW-Authenticate` header naming `invalid_token`.
- [x] `ResponseMatchesDocs` no longer lets an empty 401 body through. The existing 401 tests on every route pass against the `Problem` schema.
- [x] `OpenApiDocsTest` asserts that `/users/me` refers to `Unauthorized`, that `Unauthorized` has the `Problem` schema and the `WWW-Authenticate` header, and that `UnauthorizedOrUserMissing` is gone.
- [x] The README's known-limitations line about the empty 401 body is gone.

## Comments

- The challenge Spring Security 7 sends was already `Bearer resource_metadata="…/.well-known/oauth-protected-resource"` before this change (checked with the old entry point), so the header is unchanged. The docs example shows that shape.
- The body is written by `GlobalExceptionHandler` through MVC's exception resolver, so it is serialised exactly like every other problem.
