# 02: Show the post-merge build's output only when it fails

**What to build:** Every `git pull` of `main` with the Docker API running prints about 80 lines of BuildKit progress from `.githooks/post-merge`, even when every layer is cached. The hook's own lines ("rebuilding the running API", and on failure what to do) are what a developer needs. Build quietly and show the build's output only when it fails.

`docker compose build` takes `-q, --quiet` ("Suppress the build output"). Whether it still prints the error of a failing build is not checked yet: if it doesn't, send the build's output to a temporary file and print it only on failure.

API clients see no change.

**Blocked by:** none

**Status:** ready-for-agent

- [ ] A successful build prints nothing of its own: the pull shows the hook's "rebuilding" line, then whatever `up -d --wait` prints
- [ ] A failing build still shows why it failed, followed by the hook's existing "still on the previous version" lines
- [ ] Checked by hand, with the hooks enabled and the API container running: a pull that changes only `.scratch/` (all cached), a pull that changes `src/` (a real build), and a commit that breaks the build

## Comments

Written on 2026-12-12 in the retro of `text-length/01`, where the hook's build output filled the terminal after each merge.
