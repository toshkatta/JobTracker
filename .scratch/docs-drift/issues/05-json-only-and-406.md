# 05: The API speaks JSON only, and documents its 406

**What to build:** The API reads and writes YAML as well as JSON, without anyone choosing that, and a wrong `Accept` header gets a 406 the docs don't list.

Probed on 2026-12-03 (`docs/agents/testing.md`):

- **YAML in:** `POST /api/auth/login` with `Content-Type: application/yaml` and a YAML body logs in (200).
- **YAML out:** `GET /api/users/me` with `Accept: application/yaml` returns 200 with a YAML body.
- **Why:** springdoc depends on `jackson-dataformat-yaml` (compile scope, for `/docs.yaml`). It is in the production jar (`BOOT-INF/lib/jackson-dataformat-yaml-3.1.8.jar`), and Spring Boot registers a YAML message converter when it finds it. Nothing in the project asks for YAML.
- **406:** `Accept: application/xml` on any route, with or without a body (`GET /api/users/me`, `GET /api/job-applications`), returns 406 problem+json: `{"title": "Not Acceptable", "status": 406, "detail": "Acceptable representations: [application/json, application/*+json, application/yaml]."}`. On a protected route without a token, the 401 comes first.
- **Docs today:** request bodies are listed as `application/json` only. Responses are listed as `*/*`, which says nothing about what a client gets. No operation lists 406. The 415 `Accept` example from ticket 04 includes `application/yaml`.

## Decisions

_Decided 2026-12-03: remove YAML: the API is meant for many front ends and mobile apps, and JSON is the one format it supports (XML was never supported). Document the 406 (the recommendation, docs only)._

1. **YAML: keep it or remove it from the API?**
   - _Recommended: remove._ JSON is the API's format for every client. A second parser on unauthenticated input (login, register) adds attack surface, the docs never describe it, and the generated client types assume JSON. `/docs.yaml` should keep working, since springdoc writes it itself; check that.
   - Keep: then document `application/yaml` on every request body and response, and test both.
2. **406: document it, or leave it out?**
   - _Recommended: document._ Add a shared `NotAcceptable` response (`Problem` schema) to every operation through an `OpenApiCustomizer`, as ticket 04 did for 415. `ResponseMatchesDocs` then accepts it on every route, and a client can type it.
   - Leave it: no change, but a 406 stays an undocumented status, and `ResponseMatchesDocs` fails any test that triggers one.

## If both recommendations are taken

- Remove the YAML converter from Spring MVC's message converters, leaving springdoc's own `/docs.yaml` alone.
- Responses list `application/json` (for example with `springdoc.default-produces-media-type`), not `*/*`. Error responses stay `application/problem+json`.
- The 415 `Accept` example becomes `application/json, application/*+json`.
- Add a 406 to every operation that returns a body (see Comments: a 204 never answers 406).

**Blocked by:** None (can start immediately)

**Status:** done

- [x] `POST /api/auth/login` with a YAML body returns 415.
- [x] `GET /api/users/me` with `Accept: application/yaml` returns 406 problem+json, and its detail no longer lists `application/yaml`.
- [x] `GET /docs.yaml` still returns the OpenAPI document as YAML.
- [x] Every operation's 200/201 response lists `application/json`, not `*/*`.
- [x] `OpenApiDocsTest` asserts every operation that returns a body has a `406` referring to `NotAcceptable`, which has the `Problem` schema, and that no 204 operation has one.
- [x] The 415 `Accept` example no longer mentions YAML.

## Comments

- `/docs.yaml` was never public: `/docs/**` doesn't match it, so it answered 401. It is now in the public routes next to `/docs`, since it is the same document.
- The 406 and 415 are added by one `contentNegotiationErrors` customizer in `OpenApiConfig`, which replaces ticket 04's 415-only one.
- Correction from review: the probe above was wrong that the 406 happens on any route. Spring negotiates `Accept` only when it writes a success body, so the four 204 operations (both deletes, both logouts) answer 204 to `Accept: application/xml`, and their errors stay problem+json. The 406 is documented only on operations that return a body.
