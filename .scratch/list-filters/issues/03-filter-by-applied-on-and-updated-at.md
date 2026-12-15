# 03: Filter by Applied On and last updated

**What to build:** `appliedOnFrom`/`appliedOnBefore` and `updatedAtFrom`/`updatedAtBefore` narrow the list to a half-open range of instants. See `../spec.md`, "Implementation Decisions", "Time ranges".

**Blocked by:** 01 (Filter by several Statuses)

**Status:** ready-for-agent

- [ ] The four parameters in the filter record as `Instant`s; a value that isn't an ISO-8601 instant with an offset is a `400` naming it (probe what a bare date answers)
- [ ] `from <= value < before`, either end optional; `from` after `before` is a `400` naming the range; `from` equal to `before` is an empty list
- [ ] API docs: `format: date-time`, and each description saying whether its end is inclusive
- [ ] README: the four in the endpoint table's query
- [ ] Tests: a **Job Application** exactly at `from` matches and exactly at `before` doesn't, for both ranges; only one end set; the contradicting pair; an offset other than `Z` read as the same instant; `updatedAt` moving after a PUT
