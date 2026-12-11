# 01: Rebuild the Docker API after pulling main

**What to build:** A developer who runs the API in Docker (README, "Option 1") while working on a client gets the merged version without rebuilding by hand: pulling `main` rebuilds the image and restarts the container. A `post-merge` hook in `.githooks/` does it, next to the existing `pre-commit` hook, so it reaches every clone that has run `git config core.hooksPath .githooks`. It does nothing for anyone not running the Docker API, and nothing on any branch but `main`.

Which merges restart the API: any that changes what goes into the image (`src/`, which includes the code the OpenAPI document and Swagger UI are generated from, `pom.xml`, the Dockerfile) or the app service in `docker-compose.yaml`. A merge that changes only tickets, specs and other docs (`.scratch/`, `docs/`, `*.md`, all in `.dockerignore`) leaves every image layer cached, so the container is not replaced and the API keeps serving.

API clients see no change.

**Blocked by:** none

**Status:** done

- [x] `.githooks/post-merge` (executable, `#!/usr/bin/env bash`): on `main` only (`git symbolic-ref --short HEAD`), and only when the API container is running (`docker compose ps --status running --quiet app` prints an id), builds the image first (`docker compose --profile app build app`) and only then replaces the container (`docker compose --profile app up -d`), so the old container keeps serving throughout the build and the API is down only while the new one starts. Without Docker installed or running, it does nothing
- [x] It prints one line before the build saying why it is rebuilding, so the wait after `git pull` isn't a mystery. If the build fails, the old container is left as it was and the hook says the API is still on the previous version, with the command to retry. If the new container fails to start, the old one is already gone, so it says the API is down and points to `docker compose logs app`. Either way it exits 0: a `post-merge` hook's status can't undo the pull anyway
- [x] README, "Option 1": a sentence saying that with the hooks enabled, pulling `main` rebuilds and restarts a running API container; "Run the tests": the sentence about `.githooks/` mentions both hooks
- [x] Checked by hand, each with the hooks enabled:
  - API container running, on `main`, `git pull` brings in a commit that changes `src/`: the image is rebuilt and the container recreated (a new container id), and `/actuator/health` answers `UP` afterwards. While the image builds, the old container still answers `/actuator/health`
  - the same with a commit that changes only an OpenAPI annotation (a `@Schema` description): the container is recreated and `/docs` shows the new text
  - the same with a commit that changes only `.scratch/` or `*.md`: every layer is cached, so the container is not recreated (same container id) and the API keeps serving
  - a commit that breaks the build: the hook says the API is still on the previous version, and the old container still answers
  - on a feature branch, `git pull origin main`: nothing is rebuilt
  - API container stopped (`docker compose stop app`): `git pull` on `main` rebuilds nothing and doesn't start it
  - `git pull` with nothing new: the hook doesn't run

## Comments

Written on 2026-12-11. The developer chose that the old container keeps serving during the build, and that tickets, specs and docs never restart the API while a change to the API docs (which live in `src/`) does. They also chose rebuilding on `git pull` over a timer that polls GitHub and rebuilds from a separate checkout: merges here are followed by a pull of `main` anyway (by the developer, or at the start of the next ticket), and a timer adds moving parts and can restart the API in the middle of a client's test run.

Probed while writing it, with git 2.56.1 and Docker Compose 5.8.0:

- `post-merge` runs after a `git pull` that fast-forwards, and after `git pull --rebase` that fast-forwards; not after a pull with nothing new. It also runs on a feature branch when `main` is pulled into it, hence the branch check. Its working directory is the top of the work tree, so `docker compose` finds `docker-compose.yaml`.
- `docker compose ps --status running --quiet app` prints the container id of a running `app` service without `--profile app`, and prints nothing (exit 0) once it is stopped.

Decided during implementation on 2026-12-11:

- The hook starts the new container with `up -d --wait`, not plain `up -d`: without waiting for the health check, `up` returns as soon as the container is created, so a new container that never comes up couldn't be reported. The cost: a new container that never becomes healthy holds `git pull` for up to its health check's start period and retries (about 80 s), and since `up` can also fail before replacing the old container (the database not starting, say), the message says the API *may* be down.
- Both hooks were recorded in git as `100644`. This checkout is on a filesystem without file modes (`core.fileMode=false`), where every file looks executable, but a fresh clone elsewhere got non-executable hooks, which git ignores: `pre-commit` had never run in such a clone. Both are now `100755`.

Checked by hand on 2026-12-11, in a throwaway bare origin with this branch as `main`, a clone with the hooks enabled whose API ran as its own Compose project on port 8092 (`COMPOSE_PROJECT_NAME` and `COMPOSE_FILE` reach the hook through `git pull`'s environment), and a second clone pushing commits. `/actuator/health` was polled once a second during each pull:

- a commit changing only a `@Schema` description: rebuilt, new container id, `/docs` showed the new text; health answered `200` (Spring's `UP`; `DOWN` is `503`) throughout the 29 s build, then nothing for 8 s while the new container started, then `200`
- a commit changing only `.scratch/` and `README.md`: same container id, `200` throughout, the pull took 6 s
- a commit that doesn't compile: the hook printed that the API is still on the previous version and the retry command; same container id, `200` throughout; `git pull` exited 0
- its revert: the image came out identical to the running one, so the container was not replaced
- on a feature branch, `git pull origin main` with a `src/` change: nothing rebuilt
- with the API container stopped, `git pull` on `main`: nothing rebuilt, the container stayed `exited`
- `git pull` with nothing new: the hook didn't run

The "new container didn't start" message was not triggered by hand: it needs an image that builds but fails its health check.
