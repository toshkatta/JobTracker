# 04: Filter by salary range

**What to build:** `salaryMin` and `salaryMax` narrow the list to an inclusive salary range, leaving out **Job Applications** without a salary. See `../spec.md`, "Implementation Decisions", "Salary range".

**Blocked by:** 01 (Filter by several Statuses)

**Status:** done

- [x] Both in the filter record as whole numbers of 0 or more, a negative or non-integer value a `400` naming it
- [x] Inclusive at both ends; with either set, no salary never matches; `salaryMin` above `salaryMax` is a `400`
- [x] API docs: `minimum: 0`, and the descriptions saying both ends are inclusive and a missing salary never matches
- [x] README: both in the endpoint table's query
- [x] Tests: salaries at each end match; one past doesn't; only one end set; no salary left out; equal ends; the contradicting pair; a negative value

## Comments

2026-12-15, implementation: a negative value is a `Validation failed` `400`, `{"field": "salaryMin", "message": "must be greater than or equal to 0"}`. A value that isn't a whole number, or doesn't fit the `int32` the docs and the salary column use (`4000.5`, `lots`, `3000000000`), keeps the conversion `400` (`Failed to convert 'salaryMin' with value: '4000.5'`). `salaryMin` above `salaryMax` reuses ticket 03's range check, reported on `salaryMin` as "must not be greater than salaryMax"; the time ranges keep "must not be after". The two schemas pin `type: integer` the way ticket 03 pinned `string` for the instants, which `@Nullable` had turned into `["string", "null"]`.

2026-12-15, review: Spring's own `Integer` conversion also read hex (`salaryMin=0x1F` and `#1F` filtered by 31) and trimmed surrounding spaces, so the docs' "whole number" was looser on the server. Request parameters now go through `Integer.parseInt`, decimal only: those are the conversion `400` too. It is a binder editor (`config/RequestParameterBinding`), not a formatter: when the conversion service refuses a value, the binder retries with its default `Integer` editor, which reads hex. Ticket 03's strict `Instant` parsing moved there too, with the same answers. `+5` and `010` (ten) stay accepted, being decimal. An empty or blank value (`salaryMin=`) means no filter, tested for the empty one.

Left as it is: the range check's wording word (`after`, `greater than`) is a third `String` in `Range`, beside the two parameter names; a mix-up would show in the range tests, which assert each message.
