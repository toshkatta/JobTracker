# 01: Specs, tickets, README and API docs match the code

**What to build:** A few backend documents describe behaviour the code no longer has, or never had. Someone reading them (a person or an agent) gets a wrong picture. The front end found these while reconciling its plan against the backend at commit `223ac31`. Each one is a documentation fix; behaviour stays as it is unless an item says otherwise.

1. **`SortableFieldsTest` no longer exists.**
   - The status-and-dates spec and tickets rely on "the existing sortable-fields unit test" (`.scratch/status-and-dates/spec.md:69,75,96`; `issues/02-record-applied-on.md:16,38`; `issues/03-server-set-timestamps.md:19,35`).
   - They also say the whitelist "is derived from the response record's fields. The entity fields must use the same names".
   - Commit `70c68d9` ("own the job application list query in one module") deleted the test and replaced the derivation with a hard-coded constant in `service/JobApplicationListQuery.java:24-27`. `createdAt` and `updatedAt` now live under `timestamps.*` and are mapped explicitly (`JobApplicationListQuery.java:31-35`).
   - Those closed tickets still have boxes ticked for things that no longer describe the code. Add a note to them saying where the whitelist lives now, and how it is tested (`JobApplicationApiTest`, the sort tests).
2. **A no-op update moves `updatedAt`.**
   - The spec says `updatedAt` is set on "every update that actually changes something. A replace that changes nothing doesn't have to move it" (`.scratch/status-and-dates/issues/03-server-set-timestamps.md:8`; `spec.md:65`).
   - The code moves it on every replace and edit, unconditionally (`entity/JobApplication.java:66-69`; `entity/Note.java:48-52`).
   - The spec allows this, but say it plainly in the spec and in the `updatedAt` field descriptions: "moves on every update, even one that changes nothing". The front end relies on knowing this: it skips the request when a form is unchanged.
3. **The deleted-user 401 is documented with an empty body.**
   - `GET /api/users/me` refers to the shared `Unauthorized` response ("The body is empty; see the WWW-Authenticate header", `config/OpenApiConfig.java:137-144`).
   - But a token whose **User** no longer exists gets a problem+json 401 (`controller/UserController.java:31-38`; `error/GlobalExceptionHandler.java:81-85`). Only the operation description mentions this.
   - Document that 401 with the `Problem` schema next to the empty-body one. It is untested, because no route deletes a **User**; leave a note to that effect.
4. **The README's problem example includes `instance`.**
   - The validation-error example has `"instance": "/api/job-applications"` (`README.md:140-147`), and the shared `Problem` schema lists `instance` (`OpenApiConfig.java:98`).
   - Live responses from the running server have neither `instance` nor `type`.
   - Either drop `instance` from the example and the schema, or start sending it. Dropping it is the smaller change, and no client relies on it.
5. **The README API overview is incomplete.**
   - It says "Everything except `/auth/*` needs an `Authorization: Bearer`" (`README.md:112`).
   - `/docs`, `/swagger-ui*` and `/actuator/health` are public too (`config/SecurityConfig.java:55-61`).
6. **`docs/adr/` doesn't exist.**
   - `CLAUDE.md` and `docs/agents/domain.md` point at `docs/adr/`, but there is no such folder. The backend's decisions live in the README's "Design decisions" section and in the specs.
   - Either change the pointers to say where decisions actually live, or create the folder when the first ADR is written. Say which in `docs/agents/domain.md`.

**Blocked by:** None (can start immediately)

**Status:** done

- [x] The status-and-dates spec and tickets 02 and 03 note that the sortable-fields whitelist is now a constant in `JobApplicationListQuery`, and say which tests cover it.
- [x] The status-and-dates spec and the `updatedAt` field descriptions (job application and note responses) say it moves on every update, including one that changes nothing.
- [x] `/api/users/me` documents the deleted-user 401 as problem+json, alongside the empty-body 401.
- [x] The README example and the `Problem` schema agree with what the server sends about `instance`.
- [x] The README API overview lists the public paths outside `/auth/*`.
- [x] `CLAUDE.md` and `docs/agents/domain.md` point at where the backend's decisions actually live.
- [x] `OpenApiDocsTest` asserts the `/users/me` problem 401 and the `Problem` schema's fields, so the docs can't drift again unnoticed.

## Comments

- Item 4 is done in the response-schema-required ticket 01 commit: `instance` is dropped from the README example and the `Problem` schema, and `OpenApiDocsTest` asserts the schema lists exactly `title`, `status`, `detail` and `errors`. No error response sends `instance`; a probe of every error source confirmed it.
- Items 1-3, 5 and 6 are done. The `/users/me` 401 now refers to a shared `UnauthorizedOrUserMissing` response: problem+json with the `Problem` schema, plus the `WWW-Authenticate` header that marks Spring Security's empty-body 401. `ResponseMatchesDocs` accepts an empty body only when the response sends that challenge and the docs list the header. The problem+json case is still untested, because no route deletes a **User**. The pointers say there is no `docs/adr/` yet: decisions live in the README's "Design decisions" and the specs, and the folder is created when the first ADR is written.
- Ticket 02 supersedes the item 3 fix: every 401 is now problem+json, `UnauthorizedOrUserMissing` and the `ResponseMatchesDocs` exception are gone, and `/users/me` refers to the shared `Unauthorized` response again.
