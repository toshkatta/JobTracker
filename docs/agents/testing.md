# Running tests

## The fast loop

Every Maven run pays ~25 s before the first test (Maven, the JVM, the Spring context), so batch the classes you need into one run:

```bash
./mvnw test -Dtest='UserApiTest,OpenApiDocsTest' -Djacoco.skip=true
```

- `-Djacoco.skip=true` drops the coverage agent (~4 s). The coverage report is only written by `verify`.
- The test database container is reused between runs when `~/.testcontainers.properties` has `testcontainers.reuse.enable=true` (~10 s saved). Each run still starts from an empty schema.
- Run `./mvnw verify` once, when the change is finished, not after every step.

# Probing what the server really sends

Before writing a framework behaviour into a ticket, a spec or the API docs (a header, a status, a body shape), see it in a real response. Framework defaults change between versions: Spring Security 7's Bearer challenge carries a `resource_metadata` parameter that older versions didn't send.

## A throwaway probe test (usually cheapest)

1. Write a test class extending `AbstractIntegrationTest` that performs the request and prints what you need:

   ```java
   var response = mockMvc.perform(get("/api/users/me")).andReturn().getResponse();
   System.out.println("PROBE " + response.getStatus() + " " + response.getHeader("WWW-Authenticate"));
   ```

2. Run it alone, with the style checks and the docs check off:

   ```bash
   ./mvnw test -Dtest=ProbeTest -Dcheckstyle.skip -Dspotless.check.skip -Ddocs.check=false -Djacoco.skip=true
   ```

   - Checkstyle runs in the `validate` phase, so an unused import in a probe otherwise stops the build.
   - `-Ddocs.check=false` switches off `ResponseMatchesDocs`, which otherwise fails the probe on any behaviour the docs don't describe yet.

3. Test output goes to `target/surefire-reports/<TestClass>-output.txt`, not the console: `grep PROBE target/surefire-reports/*ProbeTest-output.txt`.
4. Delete the probe class.

To see how the behaviour was before a change, revert the main-code change for one probe run, then restore it.

## The running app

`docker compose --profile app up --build` serves the API at **http://localhost:8081** (the prod profile with docs on). Port 8080 on this machine belongs to an unrelated app.
