# 04: Document the 415 on every route that takes a body

**What to build:** Every operation with a request body answers 415 when the `Content-Type` isn't one it reads. The API docs don't list that status anywhere, so a generated client has no type for it.

Probed on 2026-12-03 (`docs/agents/testing.md`): `POST /api/auth/login` and `POST`/`PUT /api/job-applications…` with `Content-Type: text/plain`, or with none, all return:

- Status 415, `application/problem+json`: `{"title": "Unsupported Media Type", "status": 415, "detail": "Content-Type 'text/plain;charset=UTF-8' is not supported."}`
- An `Accept` header listing what the route reads: `application/json, application/yaml, application/*+json`.
- On a protected route without a token, the 401 comes first.

Behaviour stays as it is; this is docs only:

- A shared `UnsupportedMediaType` response: the `Problem` schema, plus the `Accept` header, described as the media types the route reads.
- An `OpenApiCustomizer` adds it as the `415` of every operation that has a request body, so a new route that takes a body is covered without anyone remembering to add it. Operations without a body don't get it.

**Out of scope:** a wrong `Accept` header gets an undocumented 406 problem on every route. That is a separate decision: document it everywhere, or leave it.

**Blocked by:** None (can start immediately)

**Status:** done

- [x] `POST /api/auth/login` with `Content-Type: text/plain` returns 415 problem+json titled `Unsupported Media Type`, with an `Accept` header that includes `application/json`. `ResponseMatchesDocs` passes it.
- [x] Creating a **Job Application** with `Content-Type: text/plain` returns the same 415.
- [x] `OpenApiDocsTest` asserts that every operation with a request body has a `415` referring to `UnsupportedMediaType`, and that no operation without one does.
- [x] `UnsupportedMediaType` has the `Problem` schema and the `Accept` header.

## Comments

- The `Accept` header lists `application/yaml` because a YAML message converter is on the classpath, so the routes also read YAML bodies (probed: a YAML login body returns 200). Not changed here; worth a look alongside the 406 decision.
- Ticket 05 removed YAML from the API: the `Accept` example and the 415 now name JSON only.
