# Current user

Status: ready-for-agent

## Problem Statement

A client has no way to ask who is logged in. Login and refresh responses carry tokens only, and the access token's subject is a bare id. A client that wants to show "Signed in as …", or to check that a stored session is still good when the app starts, has nothing to call. The only workaround is to remember the email typed at login, which is lost on reload and is wrong after a token refresh in another tab.

## Solution

An authenticated endpoint that returns the **User** the access token belongs to: their id and email. A client calls it after login or on startup to show who is signed in. A 401 tells it the session is no longer valid.

## User Stories

1. As a **User**, I want the app to show which email I'm signed in with, so that I know which account my **Job Applications** are going into.
2. As a **User** with more than one account, I want to see which one is active, so that I don't add a **Job Application** to the wrong account.
3. As a **User** reopening the app, I want it to know right away whether I'm still signed in, so that I land on my **Job Applications** or on the login screen without a broken in-between state.
4. As a browser client developer, I want one call that returns the current **User**'s id and email, so that I don't have to decode the JWT or cache the login email.
5. As a browser client developer, I want that call to return 401 when the access token is missing, invalid or expired, so that I can use it as a session check.
6. As a mobile client developer, I want the same endpoint with the same shape, so that both clients show the signed-in **User** the same way.
7. As a client developer, I want the response to have the same shape as the registration response, so that I can reuse one client-side model for a **User**.
8. As a **User** whose account no longer exists, I want my old token to get 401, not 404, so that the app sends me to the login screen instead of showing an error page.
9. As a client developer, I want the endpoint documented in Swagger UI under its own tag, so that I can find it next to authentication and **Job Applications**.
10. As a maintainer, I want the endpoint listed in the README's API overview, so that the summary table stays complete.

## Implementation Decisions

- **Endpoint**: `GET /api/users/me`, authenticated with a Bearer token like every non-auth route. The existing "everything else is authenticated" security rule already covers it, so no security config change is needed.
- **Response**: the existing `UserResponse` record (`id`, `email`). Its schema descriptions currently assume registration ("Id of the new account", "The registered email, lowercased"). Reword them to fit both uses, for example "Account id" and "Email, lowercased".
- **Routing**: a new `USERS` path constant next to the existing ones, and a new controller for the **User** resource rather than adding to the auth controller: auth endpoints are public, and this one is not.
- **Service**: looking up the **User** by the token's subject id is a read-only operation on the existing user repository. It can live in a small user service or in `AuthService`. Either is fine, as long as the controller stays HTTP-only.
- **Deleted user**: a valid token whose **User** no longer exists returns 401 `problem+json` (title "Authentication failed", like the other auth failures), never 404. Account deletion does not exist yet, so this is a rule for later more than a current path.
- **OpenAPI**: a new "Users" tag (description along the lines of "The account you are signed in as. Needs a Bearer token."), placed in the tag order after Authentication. The endpoint references the shared 401 response.
- **README**: add a row to the API overview table.

## Testing Decisions

- One seam, the HTTP API: a new integration test class built on `AbstractIntegrationTest`, using its `registerAndLogin` helper and a test-local user body record, not the production DTO.
- With a valid token, the response is 200 with the caller's id and email. The email is the lowercased email they registered with. Two different users each see only their own.
- Without a token, the response is 401. With a tampered token, the response is 401. The latter follows the `SecurityApiTest` pattern.
- The deleted-user 401 is not tested here. No HTTP path can delete a **User** yet, and tests stay black-box. Add the test with the account-deletion feature.
- Extend `OpenApiDocsTest` with the new path and the tag order.
- Prior art: `SecurityApiTest`, `AuthApiTest`, `OpenApiDocsTest`.

## Out of Scope

- Changing email or password.
- Deleting an account.
- Returning anything beyond id and email (creation date, counts, preferences).
