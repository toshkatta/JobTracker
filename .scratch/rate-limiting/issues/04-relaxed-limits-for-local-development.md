# 04: Relaxed rate limits for local development

**What to build:** A developer can raise the login and registration limits on their own machine, so automated test runs against a local server aren't refused. JobTracker-UI's Playwright suite registers a fresh **User** for every test, 5 per run, all from `localhost`; with the default 10 registrations an hour, the third run within an hour fails with `429`s, and two runs in quick succession can use up the 10 logins a minute. The defaults stay as they are, so a deployment that forgets a setting is still protected. Decisions are in `../spec.md`.

**Blocked by:** 02 (Rate-limit registration per client address)

**Status:** done

- [x] `application.properties` reads both limits from `LOGIN_RATE_LIMIT` and `REGISTER_RATE_LIMIT`, defaulting to the current 10 (as `JWT_SECRET` and `DOCS_ENABLED` are read)
- [x] `.env.example` gains commented-out lines that raise both limits for local development (`LOGIN_RATE_LIMIT=1000` and `REGISTER_RATE_LIMIT=1000`), with a comment saying they are for a developer's own machine and never for a deployment
- [x] `docker-compose.yaml` hands `.env` to the app container (`env_file`), so the same lines work with the API in Docker
- [x] README: a section saying that running a client's end-to-end tests against a local server needs those lines uncommented, and why, for either way of running it
- [x] The spec's "Defaults" decision says a developer's `.env` may raise them locally
- [x] Checked by hand, both from source and in Docker, on a server started with the raised limits: 11 registrations from `localhost` within a minute all answer `201`; with the lines commented out again, the 11th answers `429`

## Comments

Requested from JobTracker-UI on 2026-12-11, after it adopted the `429` (its auth ticket 10). Keeping strict limits as the default and relaxing them in a git-ignored `.env` was chosen over a relaxed default with strict values in the `prod` profile: running from source without a profile must not mean running unprotected.

Changed on 2026-12-11, before merge: the developer will also run the API in Docker while working on JobTracker-UI, and Compose passed only `JWT_SECRET` to the container, so lines of `app.rate-limit.*` properties in `.env` worked only from source. The limits now come from `LOGIN_RATE_LIMIT` and `REGISTER_RATE_LIMIT` with the defaults in `application.properties`, and Compose hands the app the whole `.env`. Checking it found the Docker image no longer built: since the `local-format` profile, a build without `CI` runs Spotless `apply`, which needs `config/`, which the Dockerfile doesn't copy (CI never builds the image). The Dockerfile now skips the style checks, which CI enforces.

Checked by hand on 2026-12-11, 11 registrations from `localhost` within a minute each time. From source (the built jar started from the repo root on port 8091) and in Docker (a separate Compose project on port 8092 with its own database): with the two lines uncommented in `.env`, all 11 answered `201`; with them commented out, the first 10 answered `201` and the 11th `429`.
