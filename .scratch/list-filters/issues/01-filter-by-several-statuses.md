# 01: Filter by several Statuses

**What to build:** `GET /api/job-applications` returns the **Job Applications** at any of the **Statuses** it is sent, and builds the seam the other filters join: a filter request record and a query made of JPA Specifications. Every decision and its reason is in `../spec.md`, "Implementation Decisions".

**Blocked by:** none

**Status:** done

- [x] A filter record bound with `@ParameterObject`, validated with Bean Validation, holding `status` as a set of **Statuses**
- [x] The list query built from Specifications (the owner check, then one per filter), replacing `findByOwnerIdAndStatus`; sorting and paging unchanged
- [x] `status=INTERVIEW&status=OFFER` and `status=INTERVIEW,OFFER` both answer the **Job Applications** at either; duplicates change nothing; `status=` means no filter; an unknown **Status** is a `400` naming `status`
- [x] API docs: `status` an array of the **Status** enum, repeated form, its description saying a comma-separated value works too
- [x] README: the endpoint table's query, an example with two **Statuses**, and the "Design decisions" bullet from the spec
- [x] Tests in `JobApplicationApiTest`: two **Statuses** repeated and comma-separated, duplicates, the empty value, an unknown one, and another **User**'s **Job Applications** never matching. Probe today's `400` for an unknown **Status** first and keep its shape

## Comments

Written on 2026-12-15 with the spec. A client reported, against the running API, that today `status=INTERVIEW&status=OFFER` answers only the **Job Applications** at **Interview**, and `status=INTERVIEW,OFFER` is a `400`. A client is waiting on this ticket to filter by several **Statuses**.

2026-12-15, implementation: `status` binds as a list, de-duplicated, not a set. A set makes the docs say `uniqueItems: true`, which refuses the duplicates the server accepts. The README bullet leaves out half-open ranges until they exist; ticket 03 adds that sentence. An unknown **Status** keeps today's `400` (`Bad Request`, `Failed to convert 'status' with value: '…'`, no `errors`); repeated values are named joined by commas. A conversion failure wins over any validation error in the same request, as before, when Spring answered it before validating.
