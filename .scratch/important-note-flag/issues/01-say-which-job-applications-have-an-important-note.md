# 01: Say which Job Applications have an important Note

**What to build:** Every **Job Application** the API returns says whether it has at least one important **Note**, in a new boolean, `hasImportantNote`. A client can already list only those with one (`hasImportantNote=true`), but on an unfiltered page it can't tell which they are without asking for the **Notes** of every **Job Application** on it.

**Blocked by:** None (can start immediately)

**Status:** done

The field means what the list's filter of the same name means: `true` with at least one **Note** flagged important, `false` otherwise, including with no **Notes**.

- [x] `hasImportantNote` is in every response that holds a **Job Application**: the list, one by id, create and replace. It is required and never null
- [x] A new **Job Application** answers `false`; replacing one keeps the value its **Notes** give it
- [x] It follows the **Notes** at once: adding, editing or deleting a **Note** changes the next answer
- [x] It can't be written: a request to create or replace a **Job Application** doesn't take it, and the request's docs don't list it. A request that sends it anyway is answered as one with any other unknown field is today, and the value sent has no effect
- [x] A change to a **Note** still doesn't move the **Job Application**'s `updatedAt`, and the field's docs say that it can change without `updatedAt` moving
- [x] The field and the filter share one definition, read in the query that loads the **Job Application**, so they can't disagree within one response
- [x] Filters, sorting, page counts and ownership stay as they are, and a **Job Application** with several important **Notes** still appears once
- [x] Listing a page takes the same number of database queries whatever the page's size
- [x] API docs: the field with its meaning and an example, in `docs/openapi.json` too
- [x] README: the features line about **Notes** says the list shows which have an important **Note**
- [x] Tests: no **Notes**, only unimportant ones, one important and two important, in the list and by id; a **Note** edited to important and back, and an important one deleted; the filter and the field agree for both `true` and `false`; the number of queries is the same for a full page of 1 and a full page of several, each with more matches after it

## Comments

2026-12-29, planning: the field shares the filter's name, so one word means one thing in the request and the response. It is on every **Job Application** response rather than the list's alone, because they all share one documented shape.

2026-12-30, planning: `updatedAt` keeps meaning "last replaced". Moving it on a **Note** change would reorder lists sorted by it and change what its filters match. The cost is that a client syncing with `updatedAtFrom` misses a changed `hasImportantNote`, so the docs warn about it.

2026-12-30, planning: a second query for the field could see a **Note** changed since the first, so `hasImportantNote=true` could return an item saying `false`. Intended approach: a read-only `@Formula` property on the `JobApplication` entity, with the filter's Specification switched to it. Accepted costs: a line of raw SQL in the entity, and the check on every load of a **Job Application**, **Note** requests included. The field isn't sortable, and **Status** has no effect on it.

2026-12-30, implementation: built as planned. The query-count test was seen to fail against a temporary extra query per **Job Application**, since a list without the field would pass it too.
