# Issue tracker: Local Markdown

Issues and specs for this repo live as markdown files in `.scratch/`.

## Conventions

- One feature per directory: `.scratch/<feature-slug>/`
- The spec is `.scratch/<feature-slug>/spec.md`
- Implementation issues are one file per ticket at `.scratch/<feature-slug>/issues/<NN>-<slug>.md`, numbered from `01`, never a single combined tickets file
- Triage state is recorded as a `Status:` line near the top of each issue file (see `triage-labels.md` for the role strings)
- Before implementing a ticket, search the other open tickets in `.scratch/` for the schemas, fields and files it touches; overlapping tickets often record facts already checked
- A ticket that adds, removes or renames an endpoint has a task to retake `docs/swagger-ui.png` (dark theme, 1280 wide, from the top of Swagger UI to the last endpoint, cut above Schemas), so the README's picture shows every endpoint
- Comments and conversation history append to the bottom of the file under a `## Comments` heading
- A ticket states behaviour a client can see ("duplicates change nothing"), not the Java types that give it ("a set"): a type can bring a side effect, such as a `Set` making the docs say `uniqueItems`
- A ticket's README and API-docs tasks describe only what its own code makes true; a spec's sentence about several tickets is split, each part going to the ticket that makes it true
- Every item of a spec's Testing Decisions and README goes into some ticket's checklist when the tickets are written. One the whole feature shares ("one test combines several filters") goes to the last ticket, which can see everything it needs
- A ticket knows a client, JobTracker-UI included, only through what this repo publishes: the API docs and the README. It never names a client's code, tools, tests, scripts or tickets; a need a client raised is written as any client's need ("a client's end-to-end tests register many **Users**")

## Branches and pull requests

Nothing is committed on `main`. Every change reaches it through a GitHub pull request that lands as a merge commit, after CI passes on it (see "Merging the pull request").

- **A ticket's implementation** goes on its own branch off an up-to-date `main`, named `<feature-slug>/<NN>-<slug>`, the same as its ticket file.
- **Planning** (specs, new tickets) goes on a branch named `plan/<feature-slug>-<NN>`, never `<feature-slug>/<NN>-…`, which names the ticket's implementation. It merges before the implementation starts.
- **Retro fixes** after a ticket merges go on `retro/<feature-slug>-<NN>`, one commit per fix while under review, as their own pull request.

## Opening the pull request

A branch starts from an up-to-date `main` and takes as many commits as the work needs; the user reviews the pull request commit by commit.

Each claim under Evidence names the commit it ran on and states only what was run: "the full suite passed 3 times on the final commit", not "passes". Check each claim against the session before `gh pr create`.

## Merging the pull request

The agent merges a pull request only when the user says they are done reviewing that one. Every pull request, a `retro/…` or `plan/…` one included, lands on `main` as a merge commit with a single commit beside it:

1. Rebase onto the latest `main` if it has moved, then squash the branch into one commit named after the ticket, or after the pull request when there is no ticket.
2. Compare the squashed commit's tree with the head the user reviewed (`git diff <reviewed-head> HEAD`). An empty diff means only history changed. Anything else (a rebase that changed code, a commit added after the review) goes back to the user before merging.
3. Push with `--force-with-lease` and wait for every check on the squashed commit to pass (`gh pr checks <N> --watch`); `gh pr merge` does not wait for them. A red check goes back to the user.
4. `gh pr merge <N> --merge --delete-branch`, run from the branch: it also checks out and pulls `main` and deletes the local branch.

## Done, blockers and reopening

A local file has nothing that closes it, so its `Status:` line does the job:

- **Done**: a ticket is done when the pull request that implements it merges to `main`. Set `Status: done` in the last commit of that branch. When every ticket in a feature is `done`, check each of the spec's Testing Decisions and README items against `main`, then set the spec's `Status:` to `done`; finished specs stay as a record.
- **Blocked by**: list tickets in the same feature by number (`03`) and tickets in another feature as `<feature-slug>/NN` (`docs-drift/05`), each followed by its title in parentheses. A ticket is unblocked when every ticket it lists is `done`; start it only then.
- **Reopening**: when the user changes their mind about something done, set the ticket's `Status:` back to `needs-triage`, or `ready-for-agent` if the change is already clear, and append what changed and why under `## Comments`. Reopen its spec the same way. A change too big to fit the old ticket becomes a new ticket instead, and the old one stays `done`.

## When a skill says "publish to the issue tracker"

Create a new file under `.scratch/<feature-slug>/` (creating the directory if needed).

## When a skill says "fetch the relevant ticket"

Read the file at the referenced path. The user will normally pass the path or the issue number directly.

## Wayfinding operations

Used by `/wayfinder`. The **map** is a file with one **child** file per ticket.

- **Map**: `.scratch/<effort>/map.md` (the Notes / Decisions-so-far / Fog body).
- **Child ticket**: `.scratch/<effort>/issues/NN-<slug>.md`, numbered from `01`, with the question in the body. A `Type:` line records the ticket type (`research`/`prototype`/`grilling`/`task`); a `Status:` line records `claimed`/`resolved`.
- **Blocking**: a `Blocked by: NN, NN` line near the top. A ticket is unblocked when every file it lists is `resolved`.
- **Frontier**: scan `.scratch/<effort>/issues/` for files that are open, unblocked, and unclaimed; first by number wins.
- **Claim**: set `Status: claimed` and save before any work.
- **Resolve**: append the answer under an `## Answer` heading, set `Status: resolved`, then append a context pointer (gist + link) to the map's Decisions-so-far in `map.md`.
