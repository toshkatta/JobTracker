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
   ./mvnw test -Dtest=ProbeTest -Dcheckstyle.skip -Dspotless.check.skip -Ddocs.check=false
   ```

   - Checkstyle runs in the `validate` phase, so an unused import in a probe otherwise stops the build.
   - `-Ddocs.check=false` switches off `ResponseMatchesDocs`, which otherwise fails the probe on any behaviour the docs don't describe yet.

3. Test output goes to `target/surefire-reports/<TestClass>-output.txt`, not the console: `grep PROBE target/surefire-reports/*ProbeTest-output.txt`.
4. Delete the probe class.

To see how the behaviour was before a change, revert the main-code change for one probe run, then restore it.

## The running app

`docker compose --profile app up --build` serves the API at **http://localhost:8081** (the prod profile with docs on). Port 8080 on this machine belongs to an unrelated app.
