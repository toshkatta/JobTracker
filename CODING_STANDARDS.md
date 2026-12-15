# Coding standards

The rules a review checks a diff against. Formatting and import order (Spotless), unused imports and declaration order (Checkstyle), and edits to existing migrations (pre-commit hook) are enforced by tooling, so they are left out here.

**Reporting:** the project owner is new to Java and Spring. Each finding names the rule, quotes the hunk, and gives the *why* in one plain sentence, so the review also teaches.

## Formatting Spotless can't fix

- **A long `@Schema` or `@Parameter` is written over several lines**, one argument per line, when a field's or parameter's annotations don't fit on one line together. Left on one line, the formatter splits a short annotation after it instead (`@TextLength(` / `max = 100` / `) String company`).
- **A chain inside an argument, or after a static call such as `Stream.of(…)`, gets one call per line by hand** once it wraps (`post(LOGIN_URL)` / `.contentType(…)` / `.content(…)`; `Stream.of(` … `)` / `.map(…)` / `.toList()`). The formatter keeps those breaks, but on its own it packs a nested chain's first calls onto one line and puts `Stream` alone above `.of(`. Checkstyle catches the third leftover, a line starting with `).`, so a review can skip it.

## Class layout

- **Public methods first, private helpers at the bottom.** Read top to bottom, a class shows its high-level steps before the details (the stepdown rule). Calling a method that is defined further down is normal. The pre-commit hook and CI check it in `src/main` (`config/check-layout.sh`), so a review can skip it.
- **One name, one meaning.** Two methods share a name only when they do the same thing from different inputs (`readBody(ResultActions, …)` / `readBody(MvcResult, …)`). A static and an instance method with the same name, or overloads that do different things, get distinct names (`refreshCookie` / `clearedRefreshCookie` / `buildRefreshCookie`).

## Naming

- **Use the glossary's words.** Domain concepts in code use the terms in `GLOSSARY.md`, and never the words it lists under _Avoid_.
- **Names say what the value holds.** A `String` holding login JSON is `credentials`, not `body`. When a name could mean an object, a string, or a JSON document, pick the one that rules out the others.
- **Methods that change state are named as actions.** `revokeFamilyForReuse`, not `reuseDetected`, which reads like a check that returns a boolean.
- **One operation keeps one name through every layer.** The controller, service and entity methods for an operation share a name that says what it does: `edit` for a **Note**, `replace` for the PUT that overwrites every field of a **Job Application**. A generic `update` says neither, and two names for one operation make readers wonder whether they differ.

## Spring layers

Each request flows controller → service → repository. Each layer has one job:

- **Controllers translate HTTP only.** They read the user with `AuthenticatedUser.id(jwt)`, validate the body with `@Valid`, call one service method, and return a response record. They never call a repository and never contain business rules.
- **Services own the logic and the transaction.** Put `@Transactional` on the public service method the controller calls, and `@Transactional(readOnly = true)` on reads. Spring applies `@Transactional` through a proxy, so on a `private` method, or on a method called from inside the same class, it does nothing.
- **Dependencies come in through the constructor**, held in `private final` fields.
- **Entities stay inside the service.** Controllers return records from `model/`, built with a static `from(entity)` factory, so changing the database never changes the API by accident.
- **Every query on user data includes the owner** (`findByIdAndOwnerId`). When the data is missing or belongs to someone else, throw a not-found exception, which becomes a 404 (see README _Design decisions_). Services load one owned record through `OwnedLookup`, which does both.
- **Entities have a `protected` no-argument constructor for JPA**, a public constructor that takes the required fields, and getters. Changes go through methods named for what they mean (`revoke()`, `rename(...)`) rather than generic setters.

## Data and types

- **Requests and responses are Java records** with Bean Validation annotations (`@NotBlank`, `@TextLength`) on request fields and `@Schema` on every field.
- **Times are `Instant`, in UTC.** Durations are `Duration`. Never a bare `long` of milliseconds.
- **Entities set every `Instant` through `StoredInstant` or `Timestamps`**, which keep microseconds, the precision Postgres stores, so a response built from the entity matches a later read. Checkstyle enforces it.
- **"Maybe there's a value" is an `Optional`.** Repository lookups return `Optional` and callers use `.orElseThrow(...)`. Public methods return a value, an `Optional`, or throw; they never return `null`.
- **Settings come from configuration** when a deployment may change them (`@ConfigurationProperties` such as `JwtProperties`: lifetimes, URLs), never from literals in main code. A value that must stay the same in every deployment is a named constant: a password-hash parameter that stored hashes depend on, or a bound or default the API docs publish to every client (the list's page sizes). Secrets come from environment variables, never from a committed properties file.
- **A setting only an annotation reads** (`@Scheduled(cron = "${…}")`) stays a plain property, not in a `@ConfigurationProperties` record: Spring resolves and checks it at startup.
- **Schema changes are a new Flyway file**, `V<next>__<what_it_does>.sql`, matching the entity change in the same commit.

## Errors and API docs

- **Errors are exceptions.** A service throws a specific exception (`NoteNotFoundException`), and `GlobalExceptionHandler` turns it into a `ProblemDetail`. Controllers do not build error responses. The one exception today is `InvalidRefreshTokenException.toProblem()`, which the web controller needs in order to attach a cookie.
- **Every endpoint is documented:** an `@Operation`, and one `@ApiResponse` per status it can return. Shared errors use `ref = OpenApiConfig.…` instead of being redefined. A status every operation of one kind can return (the 406 on any operation that returns a body, the 415 on any operation with a request body, the 400 and the 500 on every operation) is added by an `OpenApiCustomizer` in `OpenApiConfig`, so a new endpoint can't forget it. An error raised before routing (Spring Security's firewall, a filter) reaches every operation, so its status is one of these.
- **A description says a value is refused with a status** ("Any other value is refused with a 400"), never that the value is one, and it names the accepted values before "any other value".
- **Schema examples reuse `ApiExamples`.** A field's `example` uses the existing constant for that kind of value (`TIMESTAMP` for any UTC instant, the matching id constant). Add a constant only for a value of a different shape.

## Tests

- **Integration tests use the HTTP API as a black box.** They go through MockMvc and the real security chain to a real database, and check what a client sees: status, headers, body. They never call services or repositories to set up or check state when an endpoint can do it.
- **Test DTOs are separate from production DTOs**, so renaming a JSON field breaks a test.
- **Test DTOs carry every field of the response they read**, so whole-record equality checks all of them. A field left out says why in a comment: a missing field never shows up in a diff, and that is how a `createdAt` precision bug went unnoticed.
- **Expected values are literals that come from the spec**, never production constants imported into the test: a wrong constant would then pass its own test. Values that depend on configuration (token lifetimes) are pinned in `src/test/resources/application-test.properties`, so a production config change can't break unrelated tests.
- **Every assertion traces to a requirement**, from the ticket, the spec, or a pattern the sibling tests already follow. An assertion no other test makes, with no requirement behind it, is noise that breaks on harmless changes.
- **Compare with an existing behaviour when the requirement is "the same as".** If the ticket says "the same 401 as refresh", assert that the two responses are equal, rather than spelling out the title.
- **Each new behaviour has a test that fails without the change.**
- **The drift checks stay strict.** `ResponseMatchesDocs` and `OpenApiDocsTest` are how the API docs stay true to the server. A change that loosens one so a response passes is a finding: change the response or the docs instead, or say why neither can change.
- **Test names read as sentences:** `subject_behaviour[_andMore]`, such as `delete_deletesOnlyTheRequestedNote`.
- **Shared helpers live in `AbstractIntegrationTest`**, and their parameters are domain values (`email`, `password`), not pre-built JSON strings.
- **`JobApplicationClient` fixes position `"Dev"` and salary `5000`**, so tests may expect those values without setting them.
- **Helpers sit above the tests** in a test class, below the fields and `@BeforeEach`. A `@MethodSource` provider is a helper. The pre-commit hook and CI check it (`config/check-layout.sh`), so a review can skip it.

## Comments

- **Comments explain why, not what:** the reason for a non-obvious choice, a constraint, a gotcha. If a comment restates the code, rename something instead.
- **Comments and docs speak of clients, never of one client's insides.** A reason that comes from a client is written as any client's reason ("clients generate their types from /docs"); a client's code, tools, tests and tickets stay in its own repo.

## Docs

- **A design decision is a choice a reader wouldn't assume.** A README "Design decisions" bullet names the choice and its reason. A fixed bug and a framework default go in the ticket, not the README.
