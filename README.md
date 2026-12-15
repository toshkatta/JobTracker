# JobTracker API

[![CI](https://github.com/toshkatta/JobTracker/actions/workflows/ci.yml/badge.svg)](https://github.com/toshkatta/JobTracker/actions/workflows/ci.yml)

![Swagger UI](docs/swagger-ui.png)

A REST API for tracking job applications: companies, positions, statuses, salaries and interview notes. Each user only ever sees their own data. Built with Java and Spring Boot as a backend portfolio project.

## Features

- **Authentication**: registration and login with Argon2id-hashed passwords, short-lived JWT access tokens and rotating refresh tokens with theft detection (see [Design decisions](#design-decisions))
- **Job applications**: full CRUD with filtering (status, company and position text, applied-on and last-updated ranges, salary range, important notes), sorting and pagination
- **Notes**: notes attached to each job application, with an "important" flag
- **Ownership**: every query is scoped to the logged-in user; another user's data looks like it doesn't exist
- **Validation and errors**: Bean Validation, and every error (including 401) as an [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) `application/problem+json` response
- **API documentation**: OpenAPI 3 with an interactive Swagger UI, generated from the code and checked against every response the integration tests receive
- **Database migrations** with Flyway, UUIDv7 primary keys
- **Tests**: unit tests plus integration tests against a real PostgreSQL started by Testcontainers
- **Delivery**: GitHub Actions CI, Dependabot updates, and a multi-stage Docker image that runs as a non-root user

## Tech stack

| Area | Technology |
|---|---|
| Language | Java 25 |
| Framework | Spring Boot 4.2 (Web MVC, Data JPA, Validation, Security) |
| Database | PostgreSQL 18, Hibernate, Flyway |
| Auth | Spring Security OAuth2 resource server (JWT, HS256) |
| API docs | springdoc-openapi (OpenAPI 3, Swagger UI) |
| Tests | JUnit 6, Mockito, AssertJ, MockMvc, Testcontainers, JaCoCo, json-schema-validator |
| Build | Maven (wrapper included) |
| Code style | Spotless (formatting) and Checkstyle (structure), configured in `config/` |
| CI and containers | GitHub Actions, Dependabot, Docker and Docker Compose |

## Getting started

### Option 1: everything in Docker

Prerequisites: Docker, and `openssl` to generate the secret.

```bash
git clone https://github.com/toshkatta/JobTracker.git
cd JobTracker

# 1. configuration: create your own .env and set a real secret
cp .env.example .env
openssl rand -base64 32        # paste the output as JWT_SECRET in .env

# 2. build and start the API and PostgreSQL
docker compose --profile app up --build
```

The API is at http://localhost:8081. The first build takes a few minutes; later ones reuse cached layers. Stop everything with `docker compose --profile app down` (your data stays in the `pgdata` volume; add `-v` to delete it too). The API and the database come back on their own after a reboot, unless you stopped them. To have it rebuild itself whenever you pull `main`, see [Development](#development).

### Option 2: run from source

Prerequisites: JDK 25 and Docker (for the database).

```bash
# same configuration step as above (.env with a real JWT_SECRET)

# start PostgreSQL only (port 5433)
docker compose up -d

# start the API on http://localhost:8081
./mvnw spring-boot:run
```

Flyway creates the schema automatically on startup. The credentials in `docker-compose.yaml` and `application.properties` are for local development only.

### API documentation

Once it's running, interactive API documentation is at http://localhost:8081/swagger-ui.html (the raw OpenAPI document is at `/docs`, and as YAML at `/docs.yaml`). Clients can generate their types from it: every field a response always carries is marked required. Log in via `POST /api/auth/login`, then press **Authorize** and paste the access token.

### Try it

```bash
# register and log in
curl -X POST http://localhost:8081/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"email":"me@example.com","password":"a-long-password"}'

TOKEN=$(curl -s -X POST http://localhost:8081/api/auth/login \
  -H "Content-Type: application/json" \
  -d '{"email":"me@example.com","password":"a-long-password"}' | jq -r .accessToken)

# create and list job applications
curl -X POST http://localhost:8081/api/job-applications \
  -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" \
  -d '{"company":"Acme","position":"Backend Developer","status":"APPLIED","salary":5000,"appliedOn":"2026-12-02T09:30:00Z"}'

curl "http://localhost:8081/api/job-applications?status=INTERVIEW&status=OFFER&q=bank&appliedOnFrom=2026-01-01T00:00:00Z&salaryMin=4000&hasImportantNote=true&sort=salary,desc&size=10" \
  -H "Authorization: Bearer $TOKEN"
```

`appliedOn` is required: when you applied, as a UTC date-time such as `2026-12-02T09:30:00Z`, not in the future.

### Run the tests

```bash
./mvnw test                         # the tests
./mvnw test -Dtest=UserApiTest      # one test class
./mvnw verify                       # everything CI runs: tests, code-style checks, coverage report
```

Docker must be running: the integration tests start a throwaway PostgreSQL container and never touch your development database. `verify` writes a coverage report to `target/site/jacoco/index.html`. Locally it formats the code first instead of failing on formatting; CI (where `CI` is set) fails instead. To check or fix formatting on its own: `./mvnw spotless:check` and `./mvnw spotless:apply`.

To reuse the test database container between runs (about 10 seconds faster per run), add `testcontainers.reuse.enable=true` to `~/.testcontainers.properties`; each run still starts from an empty schema. Remove the container with `docker rm -f $(docker ps -q --filter label=jobtracker.checkout)`.

## Development

### Git hooks

Two hooks in `.githooks/`; enable them once per clone with `git config core.hooksPath .githooks`.

- `pre-commit` runs both style checks (no tests) before every commit.
- `post-merge` rebuilds and restarts a running API container after `main` is pulled, so it always serves the merged version. The old container keeps serving while the image builds, and a merge that changes only tickets, specs or docs leaves it running as it is.

### Running a client's end-to-end tests

A test suite registers and logs in many times from `localhost`, so the default rate limits (10 registrations an hour, 10 logins a minute) soon answer `429`: a few runs within an hour use up the registrations, and two runs in quick succession the logins. On your own machine, raise them by uncommenting `LOGIN_RATE_LIMIT` and `REGISTER_RATE_LIMIT` in your `.env` (copy them from `.env.example` if your `.env` predates them), then restart the API. This works with either way of running it. Keep them commented out anywhere but your own machine.

## API overview

All API routes are under `/api`.

- **Authentication:** everything except `/auth/*` needs an `Authorization: Bearer <access token>` header. Outside `/api`, the API docs (`/docs`, `/docs.yaml`), Swagger UI (`/swagger-ui.html`, `/swagger-ui/*`) and health checks (`/actuator/health`) are public too.
- **Public routes ignore the `Authorization` header**, so a stale access token sent along to `/auth/refresh` or `/auth/web/refresh` doesn't fail the refresh.
- **JSON only:** request and response bodies are JSON. Another `Content-Type` gets `415`, and on a route that returns a body, an `Accept` header that rules out JSON gets `406`.

The table below is a summary. Swagger UI documents every request, response and error in full.

| Method | Path | Description |
|---|---|---|
| POST | `/auth/register` | Create an account (`409` if the email is taken) |
| POST | `/auth/login` | Returns an access token and a refresh token |
| POST | `/auth/refresh` | Exchanges a refresh token for a new pair |
| POST | `/auth/logout` | Revokes the refresh token's whole family |
| POST | `/auth/web/login` | Browser login: returns the access token, and sets the refresh token in an `HttpOnly` cookie |
| POST | `/auth/web/refresh` | Browser refresh: no body; reads the cookie, returns a new access token and rotates the cookie (`401` clears it) |
| POST | `/auth/web/logout` | Browser logout: no body; revokes the cookie's whole family and clears the cookie (always `204`) |
| GET | `/users/me` | The signed-in user's id and email (`401` if the token is missing, invalid or expired, or its user no longer exists) |
| GET | `/job-applications` | List your job applications, filtered by `status`, `company`, `position`, `q`, `appliedOnFrom`, `appliedOnBefore`, `updatedAtFrom`, `updatedAtBefore`, `salaryMin`, `salaryMax` and `hasImportantNote`, paged with `page`, `size` and `sort`. Swagger UI gives each parameter's rules |
| POST | `/job-applications` | Create a job application |
| GET | `/job-applications/{id}` | Get one |
| PUT | `/job-applications/{id}` | Replace one |
| DELETE | `/job-applications/{id}` | Delete one (and its notes) |
| GET | `/job-applications/{id}/notes` | List notes, oldest first |
| POST | `/job-applications/{id}/notes` | Add a note |
| PUT | `/job-applications/{id}/notes/{noteId}` | Edit a note (replaces content and flag) |
| DELETE | `/job-applications/{id}/notes/{noteId}` | Delete a note |

Sortable fields: `id`, `company`, `position`, `status`, `salary`, `appliedOn`, `createdAt`, `updatedAt`; the default is newest `appliedOn` first, and ties are always broken by newest `id`. Statuses: `APPLIED`, `INTERVIEW`, `OFFER`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`.

Every error is `application/problem+json` with `title`, `status` and `detail`. A missing, invalid or expired access token gets `401` titled `Authentication failed`, with a `WWW-Authenticate` challenge. Validation failures return `400` and list the failing fields:

```json
{
  "title": "Validation failed",
  "status": 400,
  "detail": "Request validation failed",
  "errors": [{ "field": "company", "message": "must not be blank" }]
}
```

## Project structure

```
src/main/java/com/todoratanasov/jobtracker
├── config        security, JWT, web and OpenAPI configuration
├── controller    REST controllers and route constants
├── service       business rules and transactions
├── repository    Spring Data JPA repositories
├── entity        JPA entities
├── model         request/response DTOs (annotated for the API docs)
├── error         exceptions and the global exception handler
└── security      the authenticated user, and the 401 for a rejected access token
src/main/resources/db/migration    Flyway migrations
src/test                           unit and integration tests
config/                            shared code-style configuration (formatter, Checkstyle)
.github/                           CI workflow and Dependabot configuration
Dockerfile                         multi-stage build of the API image
docker-compose.yaml                PostgreSQL, and the API under the "app" profile
.scratch/                          feature specs and tickets, one folder per feature
GLOSSARY.md                        the domain's terms, used in code, docs and tickets
docs/openapi.json                  the committed API document; a test fails when it drifts
docs/agents/                       notes for coding agents (testing, issue tracker, glossary use)
```

Layered architecture: controllers handle HTTP only, services hold the rules, repositories talk to the database. Entities never leave the service layer; the API returns DTO records.

## Design decisions

- **Ownership returns 404, not 403.** Asking for another user's job application is indistinguishable from asking for one that doesn't exist, so ids can't be probed. Every repository query includes the owner.
- **Refresh token rotation with reuse detection.** Refresh tokens are random 256-bit values stored only as SHA-256 hashes. Each is single-use. Presenting an already-used token revokes the whole token family, because it signals theft. Logout revokes the family.
- **Expired refresh tokens are deleted a whole family at a time.** A daily job deletes a token family once its newest token has expired, used tokens included. Deleting each token at its own expiry would drop a used token's row while a newer one is still valid, and a stolen used token would then get a plain `401` instead of revoking the family.
- **Browsers get the refresh token in a cookie, mobile clients in the body.** A mobile app can keep the refresh token in the platform's secure storage. A browser app has nowhere to keep it that JavaScript can't read, so one injected script could steal a 7-day credential. The `/auth/web/*` endpoints therefore set it in an `HttpOnly; Secure; SameSite=Strict` cookie scoped to `Path=/api/auth/web`, and return only the short-lived access token in the body, which the app keeps in memory. Both variants issue tokens through the same `AuthService`; only the transport differs.
- **No CORS or CSRF configuration.** Browser clients call the API same-origin (through a reverse proxy or dev-server proxy), so no CORS rules are needed, and that is what makes `SameSite=Strict` workable. CSRF protection stays disabled because the cookie is only sent same-site and only to `/api/auth/web/*`, where the most a forged request could do is refresh tokens (whose response it cannot read) or log the user out.
- **Login and registration are rate-limited per client address, not per account.** Login and web login share one count per address (10 a minute by default); registration has its own (10 an hour by default), which slows checking emails for accounts through its `409`. Past a limit they answer `429` with a `Retry-After` header. A per-account limit would let anyone lock a user out by failing logins with their email; per address, an attacker only locks out themselves. An IPv6 address counts by its `/64`, which one machine usually holds whole. Behind a reverse proxy the client address comes from `X-Forwarded-For`, but only when the request comes from a proxy on a private-network or loopback address, so a client connecting directly from a public address can't forge it; a proxy on a public address must be listed in `server.tomcat.remoteip.internal-proxies`.
- **Login does not reveal whether an email exists.** Wrong password and unknown email return identical responses, and an unknown email still performs an Argon2id comparison so response times match.
- **Stateless access tokens.** Access tokens live 15 minutes and are validated without a database lookup.
- **UUIDv7 primary keys** are not guessable and, being time-ordered, keep database indexes efficient.
- **Text lengths count Unicode code points.** An emoji is one character, the way the OpenAPI document's `maxLength` (JSON Schema) and PostgreSQL's `VARCHAR` count it, so a request that passes a client's schema check isn't refused for its length. Bean Validation's `@Size` counts UTF-16 units instead, where an emoji is two; the password is also counted after NFC normalization.
- **List filters combine by AND, the values of one filter by OR.** `status=INTERVIEW&status=OFFER` lists the job applications at either; adding another filter narrows that further. A filter left out or sent empty doesn't narrow the list. Time ranges are half-open (`from <= value < before`) and take instants with an offset, not dates, so back-to-back ranges neither overlap nor leave a gap, and only the client decides where the user's day starts.
- **Sorting is whitelisted** to an explicit list of fields, so clients can't sort by arbitrary entity fields, and a new response field isn't sortable until someone adds it.
- **Flyway owns the schema.** Hibernate only validates it (`ddl-auto=validate`).
- **Tests treat the API as a black box.** Integration tests send real requests through the full security filter chain to a real database. Test DTOs are deliberately separate from the production ones, so renaming a JSON field breaks a test.
- **The API docs are checked against the server.** Every response an integration test receives is validated against the OpenAPI document: an undocumented status, a body the schema rejects, or a field the schema doesn't list fails the test. A request the server accepts is checked too: a query parameter the document refuses would be one a client validating against it never sends. Clients generate their types from the docs, so the docs must say exactly what the server sends. The document is also committed as `docs/openapi.json`, and a test fails when it drifts from what the server serves, so every change to the docs shows in the pull request's diff.
- **Error responses are documented once, with their exact text.** Shared `problem+json` responses live in the OpenAPI config and are referenced from every endpoint. Each has its own schema giving its exact status and title, and its detail where that never changes, so a client's generated types can tell a wrong fixture from a right one; every error response a test receives is checked against those values. Errors Spring adds by an operation's shape (the `415` on any request body, the `406` on any response body, the `400` for a malformed URL and the `500` on every operation) are added to the docs the same way, so a new endpoint can't forget them.
- **A server failure names nothing internal.** Every `500` has the same fixed detail, `An unexpected error occurred`; the exception itself goes only to the log.
- **A small, layered container image.** A multi-stage build keeps the compiler and Maven out of the final image, the Spring Boot jar is split into layers so code changes rebuild only the small top layer, and the app runs as a non-root user. No secrets are baked in; the JWT secret is passed at runtime.
- **Profiles.** `prod` is a profile, not a separate build: the same image runs everywhere and behavior is switched with environment variables.

## Known limitations

- Rate limits are kept in memory, so they reset when the app restarts, and each instance counts separately.
- Access tokens cannot be revoked before they expire (at most 15 minutes).
- A job application's company is free text, so the same company typed two ways counts as two.
- The OpenAPI document and Swagger UI are off in the `prod` profile unless `DOCS_ENABLED=true`, which turns both on.
- An encoded slash in the path (`%2F`, as in `/api/job-applications/a%2Fb`) gets a `400` HTML page from Tomcat, not a `problem+json` body: Tomcat rejects it before the request reaches the application.
- The database credentials in `docker-compose.yaml` are local development values and must be replaced in any real deployment.

## Roadmap

- [x] OpenAPI / Swagger UI documentation
- [x] GitHub Actions CI
- [x] Dockerfile and a single-command `docker compose` for the whole stack
- [x] Production profile and health checks (Spring Boot Actuator)
- [x] A web client: [JobTracker UI](https://github.com/toshkatta/JobTracker-UI), one client built on this API
- [ ] Companies as their own records, shared across a user's job applications

## License

This project is licensed under the [MIT License](LICENSE).
