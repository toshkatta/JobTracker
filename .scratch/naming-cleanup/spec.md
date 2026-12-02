# Naming cleanup

Status: ready-for-agent

## Problem Statement

The domain term is **Job Application** (see `GLOSSARY.md`, which lists "application" as a term to avoid). Several places that API clients see still say bare "application":

- The 404 error title "Application not found".
- Swagger descriptions such as "Your own applications", "The application", "Where the application currently stands", and "URL of the new application".
- The README.

In a codebase full of Spring "application" names, and for a reader of an API about applying to jobs, "application" is ambiguous. It could mean the software, a request body (`application/json`) or a **Job Application**. A client developer reading a 404 titled "Application not found" cannot tell at a glance what was missing.

## Solution

Every name, error title and description that refers to the domain concept says "job application". Spring's own names stay as they are. API clients, Swagger UI readers and README readers then see one consistent term.

## User Stories

1. As a client developer, I want a missing **Job Application** to return a 404 titled "Job application not found", so that I can tell it apart from a missing **Note** or route.
2. As a client developer, I want every Swagger description to say "job application", so that the docs match the resource names in the URLs (`/job-applications`).
3. As a client developer, I want the request and response schema descriptions to say "job application", so that generated client code and tooltips use the domain term.
4. As a README reader, I want the overview and design decisions to say "job application", so that the docs read the same as the API.
5. As a maintainer, I want the not-found exception named after the **Job Application**, so that the code uses the glossary's term too.
6. As a maintainer, I want a simple grep to confirm that no bare "application" is left, so that the cleanup can be checked mechanically and kept that way.
7. As a maintainer, I want Spring's own `Application` names left alone, so that the cleanup doesn't touch framework conventions.

## Implementation Decisions

- Rename `ApplicationNotFoundException` to `JobApplicationNotFoundException`. Its message already reads "Job application … not found".
- Change the 404 `problem+json` title from "Application not found" to "Job application not found". This changes the error contract: clients matching on the title must update. The status code and the detail are unchanged.
- Fix every OpenAPI-visible string, including:
  - The job applications tag description.
  - The notes list response description.
  - Every response and parameter description in the job applications controller ("One page of your applications", "The application", "The updated application", "URL of the new application", "Only return applications with this status").
  - The `status` schema description on both the request and the response records ("Where the application currently stands").
- Rename local variables that use bare `application` for a **Job Application** (for example in the notes service) to `jobApplication`.
- Do the same sweep over the README, for example "notes attached to each application", "Create an application", and "Asking for another user's application".
- Test method names such as `anotherUsersApplication_…` may stay. The grep below does not flag camel-case fragments, and renaming them is optional.

## Testing Decisions

- One seam, the HTTP API. No existing test asserts the old title. Add an integration assertion that a missing **Job Application** returns 404 with the title "Job application not found", extending the existing missing-job-application case in `JobApplicationApiTest`.
- The OpenAPI wording itself is checked by the grep, not by tests. A test per description would pin implementation details.
- Prior art: `JobApplicationApiTest`, which already asserts error bodies through the test-local error record.

## Out of Scope

- Spring's own names: `JobtrackerApplication`, `application.properties` and its profile variants, `spring.application.name`, `application/json` and `application/problem+json`.
- Renaming URLs, JSON fields or database objects. They already say "job application".
- Domain renames beyond "application".

## Further Notes

- `GLOSSARY.md` is currently untracked. Committing it alongside this work would give the grep rule a documented basis.
