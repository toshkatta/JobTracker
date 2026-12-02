# 01: Say "job application" everywhere

**What to build:** API clients, Swagger UI readers and README readers see one term for the domain concept: **Job Application**, never bare "application". A missing **Job Application** (or one owned by another **User**) returns a 404 titled "Job application not found" instead of "Application not found". The status code and detail are unchanged. This changes the error contract for any client that matches on the title.

The sweep covers:

- The not-found exception, which is renamed after the **Job Application**.
- Every OpenAPI-visible string that says bare "application":
  - the job applications tag description;
  - the notes list response description;
  - the job application operations' response and parameter descriptions ("One page of your applications", "The application", "The updated application", "URL of the new application", "Only return applications with this status");
  - the `status` field description on both the request and the response.
- Local variable names that hold a **Job Application**.
- The README.

Spring's own names stay as they are: the application class, `application.properties` and its profile variants, `spring.application.name`, `application/json` and `application/problem+json`. URLs, JSON fields and database objects already say "job application" and don't change. Identifiers, test method names included, say "job application" too (`anotherUsersJobApplication_…`, not `anotherUsersApplication_…`).

**Blocked by:** None (can start immediately)

**Status:** done

- [x] Requesting a missing **Job Application** returns 404 with the title "Job application not found". The existing missing-job-application integration test asserts the title.
- [x] Requesting another **User**'s **Job Application** returns the same 404 and title.
- [x] A case-insensitive whole-word search for "application" or "applications" across the source tree and README finds only Spring's own names and "job application(s)".
- [x] The OpenAPI document still loads and its existing docs tests pass.
- [x] The full build with tests and code-style checks (`./mvnw verify`) passes.
