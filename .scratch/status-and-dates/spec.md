# Statuses and dates

Status: done

## Problem Statement

A **User** tracks **Job Applications** with four statuses: Applied, Interview, Offer and Rejected. Two common outcomes don't fit:

- They took an offer: there is no **Accepted**, so the **Job Application** stays on **Offer** forever.
- They stopped pursuing it or turned an offer down: there is no **Withdrawn**, so they misuse **Rejected**, which wrongly says the company said no.

There are also no dates at all. A **User** cannot answer "when did I apply?" or "what has gone quiet for three weeks?", and the list can only be sorted by fields that say nothing about time. Its default order is by id, which happens to be creation order but is not something the **User** controls.

## Solution

- Six statuses: **Applied**, **Interview**, **Offer**, **Accepted**, **Rejected** and **Withdrawn**, as defined in `GLOSSARY.md`. Any status may change to any other.
- Every **Job Application** records **Applied On**, the date and time the **User** applied, in UTC, which they set themselves and can correct. The list is newest-applied first by default.
- The server records when each **Job Application** was created and last updated, and when each **Note** was last updated, so clients can show "last changed" and find ones that have gone quiet.

## User Stories

1. As a **User**, I want to mark a **Job Application** as **Accepted**, so that I can record the offer I took.
2. As a **User**, I want to mark a **Job Application** as **Withdrawn**, so that I can record that I stopped pursuing it without claiming the company rejected me.
3. As a **User**, I want to mark an **Offer** I turned down as **Withdrawn**, so that turning down an offer has an honest status.
4. As a **User**, I want to change a **Status** to any other **Status**, so that I can fix mistakes and record a company coming back after **Rejected**.
5. As a **User**, I want to filter my list by **Accepted** or **Withdrawn**, so that I can see those outcomes on their own.
6. As a **User**, I want to record the date and time I applied, so that I know how long I've been waiting and can tell apart several **Job Applications** sent on the same day.
7. As a **User**, I want to enter an **Applied On** in the past, so that I can add **Job Applications** I sent before I started using the tracker.
8. As a **User**, I want an **Applied On** in the future to be rejected, so that typos don't create impossible data.
9. As a **User**, I want to correct **Applied On** later, so that a wrong date isn't permanent.
10. As a **User**, I want my list to show the most recently applied first by default, so that what I'm actively pursuing is at the top.
11. As a **User**, I want **Job Applications** with the same **Applied On** to keep a stable order, so that paging doesn't skip or repeat any.
12. As a **User**, I want to sort by **Applied On** oldest first, so that I can find the ones that have waited longest.
13. As a **User**, I want to see when a **Job Application** was last updated, so that I can spot the ones that have gone quiet.
14. As a **User**, I want to sort by last updated, so that stale **Job Applications** come to the top.
15. As a **User**, I want to see when I first added a **Job Application** to the tracker, separately from when I applied, so that back-filled entries don't confuse me.
16. As a **User**, I want to see when a **Note** was last edited, so that I can tell edited notes from original ones.
17. As a **User**, I want my existing **Job Applications** and **Notes** to get sensible dates when this ships, so that I don't have to fill in every old entry by hand.
18. As a client developer, I want `appliedOn` to be required on create and replace, with a field error when it is missing, so that my form shows which field to fix.
19. As a client developer, I want `appliedOn` sent and returned as a standard ISO 8601 date-time string in UTC (for example `2026-12-02T09:30:00Z`), so that it means the same moment on every client and in every time zone.
20. As a client developer, I want the UTC rule for `appliedOn` stated in Swagger UI and the README, so that I convert the **User**'s local date and time before sending it rather than finding out from a 400.
21. As a client developer, I want `createdAt` and `updatedAt` as UTC instants that the server sets and ignores in requests, so that clients can't forge them.
22. As a client developer, I want the six statuses listed in the OpenAPI enum, so that generated clients and form dropdowns stay in step with the server.
23. As a client developer, I want the sortable fields documented, so that I know `appliedOn`, `createdAt` and `updatedAt` are allowed.
24. As a maintainer, I want the README's status list, sortable fields and curl examples updated, so that copy-pasting from the README still works.

## Implementation Decisions

- **Statuses**: add `ACCEPTED` and `WITHDRAWN` to the job application status enum, giving `APPLIED`, `INTERVIEW`, `OFFER`, `ACCEPTED`, `REJECTED`, `WITHDRAWN`. There are no transition rules, and an update may set any status. Statuses are stored as strings in a 20-character column (verified), so no migration is needed. The OpenAPI enum comes from the Java enum. The status schema descriptions and the README status list are updated.
- **Applied On**:
  - Schema: a new non-null timestamp-with-time-zone column on job applications. Existing rows are backfilled from their UUIDv7 id timestamp, the moment they were created. The column becomes NOT NULL after the backfill.
  - API: `appliedOn` is a standard ISO 8601 date-time string in UTC, for example `2026-12-02T09:30:00Z`, held as an `Instant`. The client converts the **User**'s local date and time to UTC before sending it. Responses always return it in UTC with the `Z` suffix. A date-only string such as `2026-12-02` is rejected with 400, because a time is required.
  - Requests with a non-UTC offset, such as `+02:00`: the documented contract is UTC, but the server does not reject an offset. It normalises it to the same instant in UTC, which is what Jackson does for an `Instant` by default. This avoids a custom deserializer, and the stored value is always UTC either way.
  - Validation: required on create and replace, and must not be after the current moment (past-or-present). An `Instant` is an absolute moment, so the check does not depend on the server's time zone.
  - It is returned on every job application response.
  - Documentation: the `appliedOn` schema description on both the request and the response says it is an ISO 8601 date-time in UTC (`YYYY-MM-DDTHH:mm:ssZ`) and must not be in the future, and gives a `Z`-suffixed example. The README states the same rule next to the request example, and its curl examples send a UTC date-time.
  - This is a breaking request change: clients that don't send `appliedOn` get 400.
- **createdAt / updatedAt on job applications**:
  - Schema: new non-null timestamp-with-time-zone columns, both backfilled from the UUIDv7 id timestamp.
  - The server sets them. `createdAt` is set once on insert and never updatable. `updatedAt` is set on insert and moves on every update, even one that changes nothing. Request bodies never carry them.
  - They are returned on the job application response as UTC instants.
- **updatedAt on notes**:
  - Schema: a new non-null timestamp column, backfilled from the existing `created_at`.
  - It is set on insert and on every change. Note editing (`.scratch/note-editing`) is the first operation that changes a **Note**. It is returned on the note response.
- **Mechanism for server-set timestamps**: JPA lifecycle callbacks or Spring Data auditing, whichever fits the existing entities more simply. Either way it is invisible to the API. `updatedAt` moves on every replace and edit, even one that changes nothing: the entities touch it unconditionally. A client that wants to keep it still skips the request when nothing changed.
- **A job application's updatedAt covers only its own fields**: adding, editing or deleting a **Note** does not change it. Clients that want "last activity" can combine both.
- **Sorting**:
  - The list's default sort becomes `appliedOn` descending, with `id` descending as a tie-breaker, replacing the current `id` default.
  - `appliedOn`, `createdAt` and `updatedAt` become sortable automatically, because the whitelist is derived from the response record's fields. The entity fields must use the same names, which the existing sortable-fields unit test enforces.
  - _Since commit `70c68d9`: the whitelist is no longer derived. It is the `SORTABLE_FIELDS` constant in `service/JobApplicationListQuery.java`, which maps `createdAt` and `updatedAt` to the entity's `timestamps.*` explicitly. `SortableFieldsTest` was deleted; `JobApplicationApiTest`'s sort tests cover the whitelist instead (`list_canBeSortedByEveryDocumentedField`, `list_withUnknownSortField_returns400`)._
  - The list operation's OpenAPI description, which names the sortable fields, is updated.
- **Order of work**: statuses first and independent. Then **Applied On**, which changes the request shape and default sort. Then the timestamps, which touch the same response record and migrations.

## Testing Decisions

- One seam, the HTTP API: new and updated cases in `JobApplicationApiTest` and `NotesApiTest`. The one non-HTTP test is the existing `SortableFieldsTest`, which keeps the response-derived whitelist honest against the entity. _(Deleted since; see the note under Sorting.)_
- The test client and the test-local job application body record gain `appliedOn` (and later `createdAt` and `updatedAt`). Existing create calls send `appliedOn`. Exact-equality assertions on the body record must compare only the fields the request controls, or capture the server-set timestamps first.
- **Statuses**:
  - Create a job application with `ACCEPTED`, and another with `WITHDRAWN`, then filter by each.
  - Update `REJECTED` → `APPLIED` successfully, which pins "any transition allowed".
- **Applied On**:
  - Create without it: 400 with an `appliedOn` field error.
  - Create with a moment one hour in the future: 400.
  - A moment in the past succeeds, and the response returns it unchanged in UTC with `Z`.
  - A date-only string such as `2026-12-02`: 400.
  - A value with an offset, such as `…T11:30:00+02:00`, comes back as the same instant in UTC (`…T09:30:00Z`).
  - Default list order is newest `appliedOn` first. Entries with identical `appliedOn` are ordered by id descending.
  - `sort=appliedOn,asc` works.
  - Replacing a job application can change `appliedOn`.
- **Timestamps**:
  - Create returns `createdAt` and `updatedAt`.
  - After a `PUT` that changes a field, `createdAt` is unchanged and `updatedAt` is later.
  - Values sent in the request body for either field are ignored.
  - `sort=updatedAt,desc` works.
  - Note responses include `updatedAt`, equal to or after `createdAt`.
- Backfill migrations are covered by Flyway running against the Testcontainers PostgreSQL on every test run. No dedicated migration test with pre-seeded rows is needed.
- Prior art: `JobApplicationApiTest` (create, list, `list_withUnknownSortField_returns400`), `NotesApiTest`, `SortableFieldsTest` (deleted since; see the note under Sorting).

## Out of Scope

- Status transition rules or a status history.
- Per-**Status** dates (interview date, offer date, decision date).
- Reminders or alerts for **Job Applications** that have gone quiet.
- Changing the order of the notes list, which stays oldest first by `createdAt`.
- Filtering by date range.

## Further Notes

- **Time zones**: `appliedOn` is an absolute moment in UTC, so it has no time-zone ambiguity on the server. Converting between the **User**'s local time and UTC, for both input and display, is the client's job.
- **Clock skew**: "not in the future" compares against the server's clock. A client whose clock runs a few seconds ahead and sends "now" can get a 400. Clients should send the time the **User** picked, which is usually rounded to the minute, not a fresh timestamp. If skew bites in practice, allow a small tolerance such as a minute.
- `uuid_extract_timestamp` needs PostgreSQL 17 or later. The project runs PostgreSQL 18 in both development and tests.
