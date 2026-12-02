# 03: Server-set createdAt and updatedAt

**What to build:** A **User** can see when each **Job Application** was first added to the tracker (`createdAt`, separate from **Applied On**) and when it last changed (`updatedAt`). They can sort by either to find the ones that have gone quiet. Each **Note** also shows when it last changed (`updatedAt`, next to its existing `createdAt`).

The server sets all of these timestamps:

- `createdAt` is set once on insert and never changes.
- `updatedAt` is set on insert and on every update that actually changes something. A replace that changes nothing doesn't have to move it.
- Values sent in a request body are ignored.
- They are returned as UTC instants: `createdAt` and `updatedAt` on the job application response, `updatedAt` on the note response.

A **Job Application**'s `updatedAt` covers only its own fields. Adding, editing or deleting one of its **Notes** doesn't change it.

Existing rows are backfilled:

- A **Job Application**'s timestamps from the moment it was created, taken from its time-ordered id.
- A **Note**'s `updatedAt` from its `createdAt`.

`createdAt` and `updatedAt` become sortable on the job application list through the existing whitelist. The entity fields must use the same names, which the sortable-fields unit test enforces. Update the list operation's description of the sortable fields and the README's sortable-fields list.

The test-local job application body gains both timestamps. Exact-equality assertions compare only the fields the request controls, or capture the server-set values first.

If note editing (`.scratch/note-editing`) has already landed, add a test that editing a **Note** moves its `updatedAt` forward and leaves `createdAt` alone. If it hasn't, the note-editing ticket adds that test.

**Blocked by:** 02 (Record Applied On, newest first). Both change the job application response and add migrations, which must be applied in order.

**Status:** ready-for-agent

- [ ] Creating a **Job Application** returns `createdAt` and `updatedAt`.
- [ ] After a `PUT` that changes a field, `createdAt` is unchanged and `updatedAt` is later.
- [ ] `createdAt` and `updatedAt` values sent in a create or replace body are ignored.
- [ ] `sort=updatedAt,desc` returns the most recently changed **Job Application** first, and `sort=createdAt,asc` works.
- [ ] Adding a **Note** to a **Job Application** doesn't change the **Job Application**'s `updatedAt`.
- [ ] Note responses include `updatedAt`, equal to or after `createdAt`.
- [ ] The existing sortable-fields unit test passes.
- [ ] The list operation's sortable fields in the API docs, and the README's sortable-fields list, include `createdAt` and `updatedAt`.
