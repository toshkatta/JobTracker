# 03: Bring the Docker API back after a reboot

**What to build:** A developer who runs the API in Docker (README, "Option 1") finds it down after their computer restarts. The `db` service has `restart: unless-stopped`, but `app` has no restart policy, so Docker brings back only the database. The API stays down until someone runs `up` by hand. Meanwhile `.githooks/post-merge` sees no running container and skips the rebuild without a word, so the merged version isn't served either. Give `app` the same `restart: unless-stopped` as `db`.

With `unless-stopped`, a container that was stopped on purpose (`docker compose stop app`, `down`, Ctrl-C on a foreground `up`) stays stopped across reboots, so ticket `01`'s "a stopped API isn't started" still holds.

After a reboot Docker starts containers on its own, without Compose, so `depends_on: condition: service_healthy` doesn't apply: the app can start before PostgreSQL accepts connections. It should then fail to start, exit, and be restarted by the policy until the database is up. Check that this is what happens rather than assuming it.

API clients see the API come back after the developer's machine restarts, at the same address, with the same data.

**Blocked by:** none

**Status:** ready-for-agent

- [x] `docker-compose.yaml`: `restart: unless-stopped` on the `app` service
- [x] README, "Option 1": the hooks paragraph or the one before it says that the API and database come back after a reboot unless they were stopped
- [ ] Checked by hand, with a second Compose stack beside the developer's (`docs/agents/testing.md`, "A second Docker stack"):
  - app running, Docker daemon restarted (`sudo systemctl restart docker`, run by the developer; it also restarts the developer's own stack): the app comes back and `/actuator/health` answers `UP`. Its logs show whether it started before the database and was restarted
  - app stopped with `docker compose stop app`, daemon restarted: the app stays stopped
  - after a reboot, the developer's own API on port 8081 answers without running `up`

## Comments

Written on 2026-12-14, while implementing `02`. The developer's API container had exited at 22:46 UTC on 2026-12-13, when the machine shut down (exit code 143, a graceful shutdown in its log). The machine booted again five minutes later. `jobtracker-db` came back on its own; `jobtracker-app-1` stayed `Exited`. Its restart policy was `no`.

Checked by hand on 2026-12-14 (Docker 29.10.1, live-restore off, so a daemon restart stops and restarts containers as a reboot does), with two Compose projects beside the developer's: `jt-probe2` on port 8092 with its app running, and `jt-probe3` on 8093 with its app stopped by `docker compose stop app`. The developer restarted the Docker daemon:

- `jt-probe2`: both containers came back and `/actuator/health` answered `UP`. The database was ready in about half a second, before the app first connected, so this restart didn't show the app racing it
- `jt-probe3`: the app stayed `Exited`, its database came back
- the race, forced: with `jt-probe2`'s database stopped, `docker start` on the app alone (no Compose, as after a boot). It failed twice on `UnknownHostException: db` and was restarted by the policy each time; once the database was started again, health answered `UP` within 9 s

Not checked: the developer's own API on 8081 after a real reboot. Their API container was stopped at the time (it had been since the reboot that led to this ticket), and it still has the old `no` policy until it is recreated from this `docker-compose.yaml`. The daemon restart above exercises the same path with the same Compose file.
