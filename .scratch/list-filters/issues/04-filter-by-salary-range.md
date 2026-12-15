# 04: Filter by salary range

**What to build:** `salaryMin` and `salaryMax` narrow the list to an inclusive salary range, leaving out **Job Applications** without a salary. See `../spec.md`, "Implementation Decisions", "Salary range".

**Blocked by:** 01 (Filter by several Statuses)

**Status:** ready-for-agent

- [ ] Both in the filter record as whole numbers of 0 or more, a negative or non-integer value a `400` naming it
- [ ] Inclusive at both ends; with either set, no salary never matches; `salaryMin` above `salaryMax` is a `400`
- [ ] API docs: `minimum: 0`, and the descriptions saying both ends are inclusive and a missing salary never matches
- [ ] README: both in the endpoint table's query
- [ ] Tests: salaries at each end match; one past doesn't; only one end set; no salary left out; equal ends; the contradicting pair; a negative value
