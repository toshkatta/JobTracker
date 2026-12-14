# 02: Show the post-merge build's output only when it fails

**What to build:** Every `git pull` of `main` with the Docker API running prints about 80 lines of BuildKit progress from `.githooks/post-merge`, even when every layer is cached. The hook's own lines ("rebuilding the running API", and on failure what to do) are what a developer needs. Build quietly and show the build's output only when it fails.

`docker compose build` takes `-q, --quiet` ("Suppress the build output"). Whether it still prints the error of a failing build is not checked yet: if it doesn't, send the build's output to a temporary file and print it only on failure.

API clients see no change.

**Blocked by:** none

**Status:** done

- [x] A successful build prints nothing of its own: the pull shows the hook's "rebuilding" line, then whatever `up -d --wait` prints
- [x] A failing build still shows why it failed, followed by the hook's existing "still on the previous version" lines
- [x] Checked by hand, with the hooks enabled and the API container running: a pull that changes only `.scratch/` (all cached), a pull that changes `src/` (a real build), and a commit that breaks the build

## Comments

Written on 2026-12-12 in the retro of `text-length/01`, where the hook's build output filled the terminal after each merge.

Probed on 2026-12-14 with Docker Compose 5.8.1: `build --quiet` on a failing build prints only BuildKit's summary (the Dockerfile lines and `failed to solve: ... exit code: 1`), not the failing step's own output, so the compiler errors would be lost. The hook sends the build's output to a temporary file instead (`--progress plain`, so it reads as text), prints it on failure, and removes it on exit.

Checked by hand on 2026-12-14, the same way as `01` (throwaway bare origin with this branch as `main`, a clone with the hooks enabled whose API ran as Compose project `jt-probe` on port 8092):

- a commit changing only `.scratch/`: the pull printed the hook's "rebuilding" line, then only `up -d --wait`'s container lines; same container id
- a commit changing a `@Schema` description: the same, quiet, in 33 s; new container id, `/docs` showed the new text. (A first try that only appended a comment to a `.java` file built in 11 s but gave an identical image, so the container was kept: a comment doesn't change the bytecode.)
- a commit that doesn't compile: the build's plain output (about 140 lines, with Maven's `COMPILATION ERROR` and the file and line) followed by the hook's "still on the previous version" and retry lines; same container id, `UP` throughout; `git pull` exited 0; no temporary file left behind
