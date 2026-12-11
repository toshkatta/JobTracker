# 02: An unexpected error answers 500, not "Authentication failed"

**What to build:** `GlobalExceptionHandler` has no handler for unexpected exceptions, so one escapes to the servlet container, which forwards the request to `/error`. `/error` is not in `SecurityConfig.PUBLIC_ROUTES`, so the anonymous error dispatch reaches `ProblemAuthenticationEntryPoint` and the client gets a 401 "Authentication failed" / "Missing, invalid or expired access token". The client is told to log in when the server failed. JobTracker-UI shows its general "Something went wrong" message for a 401 from register, but a 401 from a protected route, if that route answers one too, would make it refresh the token and retry the request for nothing.

Probed on 2026-12-11 against the running local backend (real Tomcat, through the UI's Vite proxy): `POST /api/auth/register` with a password of 37 × `é` (74 UTF-8 bytes) makes `BCryptPasswordEncoder` throw, and the answer is that 401. **Seen on that public route only.** No protected route was probed, because none fails on demand. There, the error dispatch still carries the `Authorization` header and may authenticate, which would give Spring Boot's default `/error` body instead of problem+json. Probe it while implementing (`docs/agents/testing.md`).

This 401 has one known trigger today, which `password-standard/01` removes. The bug stays for the next unexpected exception, so this ticket doesn't depend on that one.

**Blocked by:** none

**Status:** done

- [x] `GlobalExceptionHandler` handles any exception nothing else handles: a 500 problem+json with title "Internal Server Error" (`HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase()`, like Spring's own titles) and a fixed detail, "An unexpected error occurred", which names nothing internal. The exception and its stack trace are logged at ERROR. Spring's own exceptions (400, 405, 406, 415, ...) keep the handling `ResponseEntityExceptionHandler` gives them
- [x] An error dispatch is never answered by the authentication entry point: `SecurityConfig` permits the `ERROR` dispatcher type, so anything that still reaches `/error` (an exception thrown in a filter) shows its real status
- [x] The docs carry a shared `InternalServerError` response with an `InternalServerErrorProblem` schema (title and detail `const`, following ticket 01's decisions), added to every operation the way the 406 and 415 are, so `ResponseMatchesDocs` accepts it
- [x] Tests:
  - an integration test makes a public route and a protected route (with a valid token) throw an unexpected exception and gets the 500 problem+json body. The producer is test-only: a mocked service bean that throws, or a controller in `src/test`
  - MockMvc never forwards to `/error`, so the `ERROR` dispatch fix is checked with a probe against a real server (`@SpringBootTest(webEnvironment = RANDOM_PORT)` or the running app): before the fix the 37 × `é` registration answers 401, after it 500. Record the result in this ticket's Comments; add the test permanently if it runs within the suite's time
  - `OpenApiDocsTest` pins the new schema's literals

## Comments

JobTracker-UI already treats any 5xx as a general failure, so the 500 needs no frontend change. Its `npm run check:api` will report the new response in the docs until the UI regenerates its types with `npm run gen:api`.

- **The 37 × `é` trigger was gone** by the time this was implemented: `password-standard/01` replaced BCrypt with Argon2id, which takes it. The real-server check uses a test-only filter that throws when a request carries `X-Test-Fail-In-Filter`, so the exception escapes Spring MVC and the container forwards it to `/error`.
- **Probed on 2026-12-11 with `UnexpectedErrorApiTest` (`RANDOM_PORT`, real Tomcat):**
  - Public route (`POST /api/auth/register`), filter throws. Before the fix: 401 `{"title":"Authentication failed","detail":"Missing, invalid or expired access token"}`. After: 500.
  - Protected route (`GET /api/users/me` with a valid token), filter throws: 500 before the fix as well, since the forward carries the `Authorization` header and authenticates.
  - Either way the 500 body is Spring Boot's default `application/json` error, `{"timestamp", "status": 500, "error": "Internal Server Error", "path"}`, not the documented problem+json: `GlobalExceptionHandler` only sees exceptions thrown inside Spring MVC. Ticket 03 covers it.
  - Both probes stay in the suite: the class adds one Spring context, about 5 s.
- **Spring's own 500s get the same body.** `ResponseEntityExceptionHandler` answers `HttpMessageNotWritableException`, `MissingPathVariableException` and `ConversionNotSupportedException` with 500 and a detail of its own, which named the route's internals ("Required path variable 'id' is not present.") and broke the documented `const`. Decided with the user on 2026-12-11: `handleExceptionInternal` gives any 500 the fixed problem and logs it, while Spring's other statuses keep their handling. A test-only controller with a misnamed path variable proves it; before the change `ResponseMatchesDocs` rejected its body.
- **The body on the `/error` forward is ticket 03.** A real-server probe on 2026-12-11 found requests a client can send that land there today: Spring Security's firewall rejects `;`, `//` and an encoded `..` in the path with a 400 that has Boot's default body. That breaks the README's "every error is problem+json", so it isn't left as a someday follow-up.
