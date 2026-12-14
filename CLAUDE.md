## Agent skills

### Issue tracker

Issues and specs live as local markdown files under `.scratch/<feature>/`. Picking up, finishing or opening the PR for a ticket: `docs/agents/issue-tracker.md`.

### Triage labels

Default vocabulary: needs-triage, needs-info, ready-for-agent, ready-for-human, wontfix, done (as `Status:` lines). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one root `GLOSSARY.md`. There is no `docs/adr/` yet: decisions live in the README's "Design decisions" section and in the specs under `.scratch/`. See `docs/agents/domain.md`.

### Testing

Running tests in the fast loop, probing what the server really sends (a header, status or body shape) before writing it down, and starting a second server or Docker stack beside the developer's: `docs/agents/testing.md`.

### Formatting

Changing `config/java-formatter.xml`, trying a setting without reformatting the tree by accident, or reading its wrap values: `docs/agents/formatting.md`.
