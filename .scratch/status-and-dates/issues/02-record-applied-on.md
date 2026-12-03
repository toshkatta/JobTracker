# 02: Record Applied On, newest first

**What to build:** Every **Job Application** records **Applied On**, the date and time the **User** applied, in UTC. The **User** sets it themselves and can correct it. Their list now shows the most recently applied first by default.

API contract for `appliedOn`:

- It is a standard ISO 8601 date-time string in UTC, for example `2026-12-02T09:30:00Z`. The client converts the **User**'s local date and time to UTC before sending it.
- It is required on create and replace, and must not be later than the current moment. The check compares absolute instants, so the server's time zone doesn't matter.
- A date-only string such as `2026-12-02` is rejected with 400, because a time is required.
- A value with a non-UTC offset, such as `+02:00`, is accepted and normalised to the same instant in UTC. The documented contract is still UTC.
- Responses always return it in UTC with the `Z` suffix.
- This is a breaking request change: clients that don't send it get 400.

Existing **Job Applications** are backfilled with the moment they were created, taken from their time-ordered id, and the column is then made required.

The list's default sort becomes `appliedOn` descending, with id descending as a tie-breaker, replacing the id-only default. `appliedOn` is sortable through the existing whitelist. The entity field must be named `appliedOn` too, which the existing sortable-fields unit test enforces.

Docs:

- The `appliedOn` description on both the request and the response says it is an ISO 8601 date-time in UTC that must not be in the future, with a `Z`-suffixed example.
- The list operation's description of the sortable fields includes `appliedOn`.
- The README states the UTC rule next to the request example, its curl examples send a UTC `appliedOn`, and its sortable-fields list includes it.

The test client and the test-local job application body gain `appliedOn`. The one exact-equality assertion on a created **Job Application** is updated to match.

**Blocked by:** None (can start immediately)

**Status:** done

- [x] Creating without `appliedOn` returns 400 with an `appliedOn` field error.
- [x] Creating with a moment one hour in the future returns 400.
- [x] Creating with a past moment returns 201 and returns `appliedOn` unchanged, in UTC with `Z`. Fetching the **Job Application** returns the same value.
- [x] A date-only string such as `2026-12-02` returns 400.
- [x] A value with an offset (`…T11:30:00+02:00`) comes back as the same instant in UTC (`…T09:30:00Z`).
- [x] With no `sort` parameter, the list returns the newest `appliedOn` first, and two **Job Applications** with identical `appliedOn` come back newest id first.
- [x] `sort=appliedOn,asc` returns oldest first.
- [x] Replacing a **Job Application** with `PUT` can change its `appliedOn`.
- [x] The existing sortable-fields unit test passes.
- [x] Every other existing integration test passes after the test client sends `appliedOn`.
- [x] The OpenAPI `appliedOn` descriptions, the list operation's sortable fields and the README are updated as described.

## Comments

- The sortable-fields whitelist is no longer derived from the response record, and `SortableFieldsTest` no longer exists (commit `70c68d9`). The whitelist is the `SORTABLE_FIELDS` constant in `service/JobApplicationListQuery.java`, which maps `createdAt` and `updatedAt` to the entity's `timestamps.*` explicitly. `JobApplicationApiTest`'s sort tests cover it: `list_canBeSortedByEveryDocumentedField` and `list_withUnknownSortField_returns400`. The ticked boxes above about the sortable-fields unit test describe the code as it was then.
