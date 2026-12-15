# 01: Filter by several Statuses

**What to build:** `GET /api/job-applications` returns the **Job Applications** at any of the **Statuses** it is sent, and builds the seam the other filters join: a filter request record and a query made of JPA Specifications. Every decision and its reason is in `../spec.md`, "Implementation Decisions".

**Blocked by:** none

**Status:** ready-for-agent

- [ ] A filter record bound with `@ParameterObject`, validated with Bean Validation, holding `status` as a set of **Statuses**
- [ ] The list query built from Specifications (the owner check, then one per filter), replacing `findByOwnerIdAndStatus`; sorting and paging unchanged
- [ ] `status=INTERVIEW&status=OFFER` and `status=INTERVIEW,OFFER` both answer the **Job Applications** at either; duplicates change nothing; `status=` means no filter; an unknown **Status** is a `400` naming `status`
- [ ] API docs: `status` an array of the **Status** enum, repeated form, its description saying a comma-separated value works too
- [ ] README: the endpoint table's query, an example with two **Statuses**, and the "Design decisions" bullet from the spec
- [ ] Tests in `JobApplicationApiTest`: two **Statuses** repeated and comma-separated, duplicates, the empty value, an unknown one, and another **User**'s **Job Applications** never matching. Probe today's `400` for an unknown **Status** first and keep its shape

## Comments

Written on 2026-12-15 with the spec. A client reported, against the running API, that today `status=INTERVIEW&status=OFFER` answers only the **Job Applications** at **Interview**, and `status=INTERVIEW,OFFER` is a `400`. A client is waiting on this ticket to filter by several **Statuses**.
