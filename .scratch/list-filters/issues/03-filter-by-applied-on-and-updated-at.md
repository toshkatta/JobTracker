# 03: Filter by Applied On and last updated

**What to build:** `appliedOnFrom`/`appliedOnBefore` and `updatedAtFrom`/`updatedAtBefore` narrow the list to a half-open range of instants. See `../spec.md`, "Implementation Decisions", "Time ranges".

**Blocked by:** 01 (Filter by several Statuses)

**Status:** done

- [x] The four parameters in the filter record as `Instant`s; a value that isn't an ISO-8601 instant with an offset is a `400` naming it (probe what a bare date answers)
- [x] `from <= value < before`, either end optional; `from` after `before` is a `400` naming the range; `from` equal to `before` is an empty list
- [x] API docs: `format: date-time`, and each description saying whether its end is inclusive
- [x] README: the four in the endpoint table's query, and the end of the "List filters combine by AND" bullet in "Design decisions": ranges are half-open (`from <= value < before`) and take instants with an offset, not dates, so back-to-back ranges neither overlap nor leave a gap, and only the client decides where the **User**'s day starts
- [x] Tests: a **Job Application** exactly at `from` matches and exactly at `before` doesn't, for both ranges; only one end set; the contradicting pair; an offset other than `Z` read as the same instant; `updatedAt` moving after a PUT

## Comments

2026-12-15, implementation: a value that isn't an instant with an offset (`2026-11-01`, `2026-11-01T00:00:00`, `yesterday`) keeps Spring's conversion `400`, the shape an unknown **Status** gets: `Bad Request`, `Failed to convert 'appliedOnFrom' with value: '2026-11-01'`, no `errors`. A contradicting range is a `Validation failed` `400` with one `errors` entry on the range's start, `{"field": "appliedOnFrom", "message": "must not be after appliedOnBefore"}`, so it names a parameter the client sent and the other end in the message. The four parameters are documented as `type: string`, not `["string", "null"]`: a query parameter is left out, never null.

2026-12-15, review: Spring's own `Instant` formatter also read a number as epoch milliseconds (`appliedOnFrom=20261101` was a `200`, a moment in 1970) and an RFC 1123 date. Request parameters now go through `Instant.parse` alone, so both are the conversion `400` above; JSON bodies are unaffected (Jackson). A bound finer than a microsecond is rounded up to the next one the database can store, keeping `from <= value < before` exact; the driver would otherwise round it to the nearest, to either side of a stored value. Probed on a real server: a bare `+` in an offset arrives as a space and is a `400` (`'2026-11-15T14:00:00 02:00'`), `%2B` works; the descriptions say so.

Left as it is: a contradicting range is reported on its start parameter only (`appliedOnFrom`, "must not be after appliedOnBefore"). One entry naming a parameter the client sent keeps the `errors` shape every client already maps to inputs; the message names the other end.
