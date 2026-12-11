# Issue tracker: Local Markdown

Issues and specs for this repo live as markdown files in `.scratch/`.

## Conventions

- One feature per directory: `.scratch/<feature-slug>/`
- The spec is `.scratch/<feature-slug>/spec.md`
- Implementation issues are one file per ticket at `.scratch/<feature-slug>/issues/<NN>-<slug>.md`, numbered from `01`, never a single combined tickets file
- Triage state is recorded as a `Status:` line near the top of each issue file (see `triage-labels.md` for the role strings)
- Before implementing a ticket, search the other open tickets in `.scratch/` for the schemas, fields and files it touches; overlapping tickets often record facts already checked
- Comments and conversation history append to the bottom of the file under a `## Comments` heading
- A ticket knows a client, JobTracker-UI included, only through what this repo publishes: the API docs and the README. It never names a client's code, tools, tests, scripts or tickets; a need a client raised is written as any client's need ("a client's end-to-end tests register many **Users**")

## Branches and pull requests

Nothing is committed on `main`. Every change reaches it through a GitHub pull request that is squash-merged, after CI passes on it.

- **A ticket's implementation** goes on its own branch off an up-to-date `main`, named `<feature-slug>/<NN>-<slug>`, the same as its ticket file.
- **Planning** (specs, new tickets) goes on a branch named `plan/<feature-slug>-<NN>`, never `<feature-slug>/<NN>-…`, which names the ticket's implementation. It merges before the implementation starts.
- **Retro fixes** after a ticket merges go on `retro/<feature-slug>-<NN>`, one commit per fix, as their own pull request.

## Done, blockers and reopening

A local file has nothing that closes it, so its `Status:` line does the job:

- **Done**: a ticket is done when the pull request that implements it merges to `main`. Set `Status: done` in the last commit of that branch. When every ticket in a feature is `done`, set the spec's `Status:` to `done` too; finished specs stay as a record.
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
