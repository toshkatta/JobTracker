# 01: The docs give each error response its exact title and detail

**What to build:** Every error response in the OpenAPI document points at one shared `Problem` schema, whose only examples are the validation ones ("Validation failed", 400). A client that generates types from `/docs` (JobTracker-UI uses openapi-typescript) learns that a 401 is problem+json and nothing about what it says. To fake the refresh refusal, the front end had to read `InvalidRefreshTokenException`. openapi-typescript copies only schema-property `example` (as `@example`) and `const`/`enum` (as literal types); examples on a response or media type never reach the generated file. So each response gets its own schema carrying its title, status and detail.

Probed on 2026-12-05 (`docs/agents/testing.md`):

- **Spring's own errors use the HTTP reason phrase as `title`**, on public and protected routes alike:
  - Malformed JSON or an empty body: `{"title": "Bad Request", "status": 400, "detail": "Failed to read request"}`.
  - A path id or enum query value that doesn't convert (`/job-applications/abc`, `/notes/abc`, `?status=NOPE`): title "Bad Request", detail `Failed to convert '<param>' with value: '<value>'`.
  - 415: title "Unsupported Media Type", detail `Content-Type 'text/plain;charset=UTF-8' is not supported.`
  - 406: title "Not Acceptable", detail `Acceptable representations: [application/json, application/*+json].`
- **Our own errors:**
  - Validation: "Validation failed" / "Request validation failed" with `errors[]`.
  - Unknown sort field: "Invalid sort parameter" / `Cannot sort by '<field>'`.
  - 404s: "Job application not found" / `Job application <id> not found`, and "Note not found" / `Note <id> not found`.
  - 409: "Email already registered" / `Email <email> is already registered`.
- **Every 401 has title "Authentication failed".** The detail is:
  - "Missing, invalid or expired access token" for a missing or rejected access token.
  - "Invalid email or password" for login.
  - "Invalid refresh token" for refresh, with or without a cookie.
  - `User <id> no longer exists` on users/me. That one is in the code, but no test can produce it.
- **404s by route:** the note list and create routes (`GET`/`POST .../notes`) can answer only "Job application not found". Only `PUT`/`DELETE .../notes/{noteId}` can answer either 404.

## Decisions

_Decided 2026-12-05 in a grilling session with the user._

1. **One schema per shared response**, named `<Response>Problem`. The 404 is split in two: `JobApplicationNotFound` (job application routes, the note list and create) and `NoteNotFound` (note PUT and DELETE). OpenAPI allows one response per status per operation, so a schema covers every error its response can carry.
2. **`title` and `status` are literal types:** `const`, or `enum` where a response carries several titles. The front end reads only `response.status` at runtime and never branches on title or detail, so a wording change breaks only fixtures, which is the drift this is meant to catch.
3. **`detail` is `const` only where the text never changes** (InvalidCredentials, InvalidRefreshToken, InvalidRefreshCookie). Elsewhere it gets a realistic `example`, and the response description gives its shape. openapi-typescript ignores `pattern`, so no regex.
4. **Each schema is `allOf: [{$ref: Problem}, {inline overlay}]`**, built by one helper in `OpenApiConfig`. The overlay must stay inline: `ResponseMatchesDocs` adds `additionalProperties: false` to every component schema with `properties`, so a named overlay would reject `status` and the rest. `Problem` stays the base and loses its title/status/detail examples (`ProblemFieldError` keeps its own), so a 401's hover doesn't show "Validation failed".
5. **The strings live once, in main code.** Exceptions expose their title (and detail, where fixed) as `public static final` constants. `GlobalExceptionHandler` and `OpenApiConfig` both read them. Spring's titles come from `HttpStatus.<X>.getReasonPhrase()`. Tests don't import them (CODING_STANDARDS, Tests): `ResponseMatchesDocs` enforces the literals on every response a test receives, and `OpenApiDocsTest` pins each one as a literal from this ticket.
6. **No glossary change, no ADR.** README's "Error responses are documented once" is rewritten.

## The schemas

| Response | `status` | `title` | `detail` |
|---|---|---|---|
| `BadRequest` | 400 | enum: "Validation failed", "Invalid sort parameter", "Bad Request" | example "Request validation failed"; `errors` optional as today |
| `Unauthorized` | 401 | "Authentication failed" | example "Missing, invalid or expired access token" |
| `InvalidCredentials` | 401 | "Authentication failed" | const "Invalid email or password" |
| `InvalidRefreshToken` | 401 | "Authentication failed" | const "Invalid refresh token" |
| `InvalidRefreshCookie` | 401 | "Authentication failed" | const "Invalid refresh token" |
| `JobApplicationNotFound` | 404 | "Job application not found" | example "Job application 01890a5d-ac96-774b-bcce-b302099a8057 not found" |
| `NoteNotFound` | 404 | enum: "Job application not found", "Note not found" | example "Note 01890a5d-ac96-774b-bcce-b302099a8057 not found" |
| `EmailConflict` | 409 | "Email already registered" | example "Email jane@example.com is already registered" |
| `UnsupportedMediaType` | 415 | "Unsupported Media Type" | example "Content-Type 'text/plain;charset=UTF-8' is not supported." |
| `NotAcceptable` | 406 | "Not Acceptable" | example "Acceptable representations: [application/json, application/*+json]." |

Ids and emails in examples reuse the matching `ApiExamples` constants (CODING_STANDARDS, Errors and API docs). The values above only show their shape.

**Blocked by:** None (can start immediately)

**Status:** done

- [x] Each response in the table has a `<Response>Problem` schema, `allOf` the `Problem` base plus an inline overlay, with the `status`, `title` and `detail` shown.
- [x] `NotFound` is gone: job application routes and the note list/create use `JobApplicationNotFound`; note PUT/DELETE use `NoteNotFound`.
- [x] `Problem`'s title, status and detail carry no examples.
- [x] `GlobalExceptionHandler`, `InvalidRefreshTokenException.toProblem()` and `OpenApiConfig` read the same title and detail constants; Spring's titles come from `HttpStatus` reason phrases.
- [x] `OpenApiDocsTest` pins every schema's literal `status`, `title` (const or enum) and fixed `detail` as literals, and checks which response each 404 refers to. The existing tests that expect every 401/406/415 to use `Problem` now expect the matching `<Response>Problem`.
- [x] `ResponseMatchesDocs` is not loosened; every existing test passes against the new schemas.
- [x] README "Design decisions": the "documented once" bullet says each shared response has its own schema with its exact title (and detail where it never changes), checked against every test response.

## For JobTracker-UI

After this merges, `npm run gen:api` against the running backend gives `components["schemas"]` the ten `<Response>Problem` schemas above, each `Problem & { overlay }`. Path and status types pick them up, so a fake built with `response(401).json(...)` must match. `status` and `title` are literal types everywhere. `detail` is literal only for login ("Invalid email or password") and refresh ("Invalid refresh token"); elsewhere it's a `string` with an `@example`. The app still reads only `response.status` at runtime.

## Comments

- The 401 title and the validation title and detail have no exception class of their own, so they live on `GlobalExceptionHandler` (`AUTHENTICATION_FAILED_TITLE`, `VALIDATION_FAILED_TITLE`, `VALIDATION_FAILED_DETAIL`); `InvalidRefreshTokenException.toProblem()` reads the 401 title from there.
- Examples for details that change are built by the exception itself (`new JobApplicationNotFoundException(<ApiExamples id>).getMessage()`), so an example can't drift from the format. Spring's 406/415 detail examples are literals.
- Checked that `ResponseMatchesDocs` enforces the literals: with InvalidCredentials' documented detail changed on purpose, `AuthApiTest.login_failsIdentically_forWrongPasswordAndUnknownEmail` failed against its documented schema.
