# 01: The OpenAPI document marks response fields required and salary nullable

**What to build:** The front end generates its TypeScript types from `GET /docs` with openapi-typescript. In the current OpenAPI document, the response schemas have no `required` list:
- `JobApplicationResponse`
- `NoteResponse`
- `UserResponse`
- `WebTokenResponse`
- `TokenResponse`
- `Problem`
- `ProblemFieldError`

As a result, every field in the generated types is optional (`id?: string`, `company?: string`, `accessToken?: string`, …), even though the server always sends them.

`salary` has the opposite problem. The server sends `null` when no salary is set, and accepts `null` in a request, but the schema declares a plain `integer` in both `JobApplicationRequest` and `JobApplicationResponse`. The generated types therefore say `salary?: number`. The client can't send `salary: null` when an **Offer**'s salary is removed, and it doesn't expect the `null` it receives.

Salary is optional on purpose. A **Job Application** usually has no salary when it is created, and one is added later when the company makes an offer. That optionality has to show up as `null`, not as a missing field.

This is a documentation fix only. The JSON the API sends and accepts doesn't change.

The fix:
- Every field the server always sends is marked required in the response schemas. That includes `salary`, which is always present, sometimes as `null`.
- `Problem.errors` stays optional, since it appears only on validation failures. Every other `Problem` field is required, as is every `ProblemFieldError` field.
- `salary` is nullable in both the request and the response. The document is OpenAPI 3.1, so that is `type: ["integer", "null"]`.
- `NoteRequest.important` (omitted or `null` means false) stays optional and becomes nullable the same way.

Springdoc 3 reads `@Schema(requiredMode = REQUIRED)` and `@Schema(types = {"integer", "null"})` on record components. A springdoc property customiser is an alternative, if annotating every field is too noisy.

**Why now:** the front end treats the generated types as the API contract. If a test's fake response leaves out a field, type checking should fail. That only works once the fields are required. The front end's project-setup ticket 04 waits on this issue.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] Every field of `JobApplicationResponse`, `NoteResponse`, `UserResponse`, `WebTokenResponse` and `TokenResponse` is listed in its schema's `required`.
- [ ] `Problem` lists `title`, `status` and `detail` as required, but not `errors`. `ProblemFieldError` lists `field` and `message`.
- [ ] `salary` is `["integer", "null"]` in `JobApplicationRequest` and `JobApplicationResponse`, keeping `format: int32` and `minimum: 0` on the request.
- [ ] `NoteRequest.important` is nullable and not required.
- [ ] Request schemas keep their current `required` lists.
- [ ] `OpenApiDocsTest` asserts the required lists and the nullable `salary`, so a new response field without the annotation fails the build.
- [ ] No change to response bodies: the existing API tests pass unchanged.
