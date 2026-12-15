# Running tests

## The fast loop

Every Maven run pays ~25 s before the first test (Maven, the JVM, the Spring context), so batch the classes you need into one run:

```bash
./mvnw test -Dtest='UserApiTest,OpenApiDocsTest' -Djacoco.skip=true
```

- `-Djacoco.skip=true` drops the coverage agent (~4 s). The coverage report is only written by `verify`.
- A change to the API docs: add `OpenApiSnapshotTest` to the batch with `-Ddocs.snapshot.update=true`, then read `git diff docs/openapi.json`. One run checks the change and rewrites the snapshot.
- The test database container is reused between runs when `~/.testcontainers.properties` has `testcontainers.reuse.enable=true` (~10 s saved). Each run still starts from an empty schema.
- Run `./mvnw verify` once, after the review fixes. The commit before review rests on the targeted runs.
- A local run formats `src` with Spotless before compiling (the `local-format` profile; CI only checks), so re-read a file before an exact-text edit after a run.
- Read the outcome from the console: drop `-q`, which prints nothing on success, and grep `Tests run:|FAIL`. `target/surefire-reports/` keeps the reports of deleted test classes until `./mvnw clean`, failures included.

## Proving a new test red

Run each new test on its own (`-Dtest='LoginRateLimitApiTest#login_fourthFromOneAddress_returns429WithRetryAfter'`) to see it fail without the change. Tests that share a Spring context share its state (rate-limit counts, rows), so in a batch a test can fail only because another ran first.

A test that already passes before the change proves nothing: give it a case only the change can satisfy (a second job application the filter must leave out).

A page total from a short first page comes from that page's own rows: Spring Data runs the count query only when the page is full. To test a total, page with `size=1` over two or more matches.

A change that is only a setting is undone for one run by passing the old value to Maven (`-Dserver.forward-headers-strategy=none`), which overrides the properties files; no file edit to restore.

# Probing what the server really sends

Before writing a framework behaviour into a ticket, a spec or the API docs (a header, a status, a body shape), see it in a real response. Framework defaults change between versions: Spring Security 7's Bearer challenge carries a `resource_metadata` parameter that older versions didn't send.

A change to `/docs` shows in the diff of `docs/openapi.json` after `./mvnw test -Dtest=OpenApiSnapshotTest -Ddocs.snapshot.update=true -Djacoco.skip=true`, so a ticket's claim about the docs is checked there before the pull request opens.

A claim about every route needs one probe per kind of route it covers: one that returns a body, a 204, a public one, a protected one. A claim backed by fewer probes names the routes it was seen on. (Ticket 05 of docs-drift said a 406 happens on any route after probing only routes with a body; the 204 routes never send one.) The same goes for fields: a claim about several fields needs a probe per field. (Ticket 01 of text-length said `email` had the same length gap as `company` after probing only `company`; `@Email` already refuses the characters that cause it.)

Before recording a gap between the docs and the server as unreachable, probe for a real request that reaches it. A firewall rejection or a malformed URL often does. (Ticket 02 of error-contract called the `/error` body gap hypothetical; a `;` in the path reached it.)

## A throwaway probe test (usually cheapest)

1. Write a test class extending `AbstractIntegrationTest` that performs the request and prints what you need:

   ```java
   var response = mockMvc.perform(get("/api/users/me")).andReturn().getResponse();
   System.out.println("PROBE " + response.getStatus() + " " + response.getHeader("WWW-Authenticate"));
   ```

   The API docs sit outside `/api`: fetch `ApiPaths.API_DOCS` (`/docs`). A probe that gets a 401 for the docs has put them under `/api`.

2. Run it alone, with the style checks and the docs check off:

   ```bash
   ./mvnw test -Dtest=ProbeTest -Dcheckstyle.skip -Dspotless.check.skip -Ddocs.check=false -Djacoco.skip=true
   ```

   - Checkstyle runs in the `validate` phase, so an unused import in a probe otherwise stops the build.
   - `-Ddocs.check=false` switches off `ResponseMatchesDocs`, which otherwise fails the probe on any behaviour the docs don't describe yet.

3. Test output goes to `target/surefire-reports/<TestClass>-output.txt`, not the console: `grep PROBE target/surefire-reports/*ProbeTest-output.txt`.
4. Delete the probe class.

What the container hands the app (the client address, raw headers): register the probe filter as a `FilterRegistrationBean` with `Ordered.HIGHEST_PRECEDENCE`, or Spring Security answers first.

To see how the behaviour was before a change, revert the main-code change for one probe run, then restore it.

A setting's startup behaviour: pass it to Maven (`./mvnw test -Dtest=AuthApiTest -Dapp.x=bad -Djacoco.skip=true`), which overrides the properties files, then grep the console.

MockMvc has no servlet container, so it never shows the `/error` forward, Spring Security's firewall answer to a malformed URL, Tomcat's own answers, or Tomcat's decoding of a query string (a bare `+` arrives as a space; MockMvc's `queryParam` keeps it). Probe those from a temporary method in `UnexpectedErrorApiTest`, which runs a real server and sends requests with `HttpClient`.

A controller in `src/test` sits in the app's package, so `WebConfig` maps it under `/api` like the real ones. Map it without the prefix and request `ApiPaths.API_PREFIX + path`.

## The running app

The developer's API runs all the time in Docker at **http://localhost:8081** (`docker compose --profile app up -d --build`: the prod profile with docs on), with their data and the raised rate limits from their `.env`. Pulling `main` rebuilds it (`.githooks/post-merge`). Port 8080 on this machine belongs to an unrelated app.

A probe against a real server leaves that one alone:

- Start your own on a free port: the built jar from the repo root (so it reads `.env`) with `--server.port=8091`, after `ss -ltn | grep ':809'` shows the port free. On 8081 your server fails to bind, and your health check and probes answer from the developer's API.
- The jar shares the developer's database, so delete any rows a probe creates. When only the status matters, send an invalid body: a `400` still counts against the rate limits and creates no row.

## A second Docker stack

To check the image, Compose or a git hook without touching the developer's stack, run a second Compose project beside it. An override file clears what would clash (the fixed `container_name`, both published ports) and gives the app port 8092:

```yaml
# override.yaml, in the scratchpad
services:
  db:
    container_name: jt-probe-db
    ports: !reset []
    volumes: !reset []
  app:
    ports: !override
      - "127.0.0.1:8092:8081"
```

```bash
export COMPOSE_PROJECT_NAME=jt-probe COMPOSE_FILE=docker-compose.yaml:<scratchpad>/override.yaml
docker compose --profile app up -d --build --wait    # its own empty database; the API on 8092
docker compose --profile app down -v --rmi local     # remove it all afterwards
```

The two variables reach every `docker compose` run from that shell, a git hook's included. To drive a hook through `git pull`, push commits from one clone to a throwaway bare origin (`git clone --bare . origin.git`) and pull them into another with the hooks enabled. Point the origin's `HEAD` at `main` first (`git -C origin.git symbolic-ref HEAD refs/heads/main`): a bare clone's `HEAD` is the branch checked out here, and the clones would start on it.

## What ships in production

- The production classpath is the packaged jar's `BOOT-INF/lib`, which settles what a library or converter the tests see is also there:

  ```bash
  ./mvnw -q package -DskipTests -Djacoco.skip=true && unzip -l target/*.jar | grep BOOT-INF/lib
  ```

- To find why a library is there, use `./mvnw dependency:tree -Dverbose`. The plain tree shows only the first path to it, which may be a test dependency hiding a compile-scope one.
- A dependency's latest version: read `https://repo1.maven.org/maven2/<group path>/<artifact>/maven-metadata.xml`. The search API at `search.maven.org` lags behind it (it named Bucket4j 8.14.0 while 8.23.0 was out).
