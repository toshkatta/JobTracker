# 01: Accepted and Withdrawn statuses

**What to build:** A **User** can record the two outcomes the four existing statuses can't. **Accepted** means they took the offer. **Withdrawn** means they stopped pursuing it, including turning down an **Offer**. The six statuses are `APPLIED`, `INTERVIEW`, `OFFER`, `ACCEPTED`, `REJECTED` and `WITHDRAWN`, as defined in the glossary. A **Job Application** can be created, filtered and updated with either new status. Any status may change to any other; there are no transition rules.

Statuses are stored by name in a 20-character column, so no migration is needed. The API docs enum follows the code. Update any `status` field description that lists the values, and the README's status list.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] Creating a **Job Application** with `ACCEPTED` returns 201 with that status. So does creating one with `WITHDRAWN`.
- [ ] Filtering the list by `ACCEPTED` returns only the **User**'s **Accepted** ones. Filtering by `WITHDRAWN` returns only the **Withdrawn** ones.
- [ ] Updating a **Job Application** from `REJECTED` to `APPLIED` succeeds, which pins "any transition allowed".
- [ ] The OpenAPI document lists all six statuses in the status enum.
- [ ] The README's status list shows all six.
