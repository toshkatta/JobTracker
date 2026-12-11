# 04: Relaxed rate limits for local development

**What to build:** A developer can raise the login and registration limits on their own machine, so automated test runs against a local server aren't refused. JobTracker-UI's Playwright suite registers a fresh **User** for every test, 5 per run, all from `localhost`; with the default 10 registrations an hour, the third run within an hour fails with `429`s, and two runs in quick succession can use up the 10 logins a minute. The defaults stay as they are, so a deployment that forgets a setting is still protected. Decisions are in `../spec.md`.

**Blocked by:** 02 (Rate-limit registration per client address)

**Status:** done

- [x] `.env.example` gains commented-out lines that raise both limits for local development (`app.rate-limit.login.requests=1000` and `app.rate-limit.register.requests=1000`), with a comment saying they are for a developer's own machine and never for a deployment. `application.properties` already imports `.env` as properties, so no code changes
- [x] README, "Run from source": a sentence saying that running a client's end-to-end tests against the local server needs those lines uncommented, and why
- [x] The spec's "Defaults" decision says a developer's `.env` may raise them locally
- [x] Checked by hand on a server started with the raised limits: 11 registrations from `localhost` within a minute all answer `201`; with the lines commented out again, the 11th answers `429`

## Comments

Requested from JobTracker-UI on 2026-12-11, after it adopted the `429` (its auth ticket 10). Keeping strict limits as the default and relaxing them in a git-ignored `.env` was chosen over a relaxed default with strict values in the `prod` profile: running from source without a profile must not mean running unprotected.

Checked by hand on 2026-12-11 with the built jar, started from the repo root (so it reads `.env`) on port 8091: with the two lines uncommented in `.env`, 11 registrations from `localhost` within a minute all answered `201`; with them commented out, the first 10 answered `201` and the 11th `429`. Docker Compose also reads `.env` (for `${JWT_SECRET}`) and accepts the dotted keys, but passes only `JWT_SECRET` to the app container, so the raised limits apply only when running from source.
