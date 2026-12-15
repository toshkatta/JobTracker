# 05: Filter by important Note

**What to build:** `hasImportantNote=true` narrows the list to **Job Applications** with at least one important **Note**; `false` to the rest. See `../spec.md`, "Implementation Decisions", "Important Note".

**Blocked by:** 01 (Filter by several Statuses)

**Status:** ready-for-agent

- [ ] `hasImportantNote` in the filter record as an optional boolean; anything but `true` or `false` is a `400` naming it
- [ ] A Specification with an `EXISTS` subquery on **Notes**, so a **Job Application** with several important **Notes** appears once and the page counts stay right
- [ ] API docs: the parameter's meaning for `true`, `false` and left out
- [ ] README: the parameter in the endpoint table's query
- [ ] Tests: important **Note** matches `true`; only unimportant **Notes** and no **Notes** match `false`; two important **Notes** appear once and `totalElements` counts it once; a **Note** edited to unimportant moves it
