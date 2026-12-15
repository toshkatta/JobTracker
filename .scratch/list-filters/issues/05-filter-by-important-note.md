# 05: Filter by important Note

**What to build:** `hasImportantNote=true` narrows the list to **Job Applications** with at least one important **Note**; `false` to the rest. See `../spec.md`, "Implementation Decisions", "Important Note".

**Blocked by:** 01 (Filter by several Statuses)

**Status:** done

- [x] `hasImportantNote` in the filter record as an optional boolean; anything but `true` or `false` is a `400` naming it
- [x] A Specification with an `EXISTS` subquery on **Notes**, so a **Job Application** with several important **Notes** appears once and the page counts stay right
- [x] API docs: the parameter's meaning for `true`, `false` and left out
- [x] README: the parameter in the endpoint table's query
- [x] Tests: important **Note** matches `true`; only unimportant **Notes** and no **Notes** match `false`; two important **Notes** appear once and `totalElements` counts it once; a **Note** edited to unimportant moves it

## Comments

2026-12-15, implementation: only `true` and `false` are read, as the docs' `type: boolean` says. Spring's own conversion also reads `yes`, `on`, `1` and `TRUE`, and its default editor would be retried after a refusal, so `Boolean` joins the strict editors in `config/RequestParameterBinding` (ticket 04). Anything else keeps the conversion `400`, `Failed to convert 'hasImportantNote' with value: 'yes'`; an empty value means no filter, tested.

2026-12-15, review: probed by dropping the `Boolean` editor for one run: `yes`, `1`, `on` and `TRUE` were then a `200`, `maybe` a `400`, which is what the Comment above says. The "counted once" test now pages with `size=1`, so the total comes from Spring Data's count query (a short first page takes its total from its own rows), and ownership is checked on the `false` side too. The note helpers moved to `AbstractIntegrationTest`, shared with `NotesApiTest`.

Owned here for the feature, as the last ticket: the spec's "one test combines several filters with sorting and paging" (`list_withSeveralFilters_combinesThemByAnd_andSortsAndPagesTheResult`, a decoy failing each filter alone) and its README "example with several filters", which ticket 01 had narrowed to two **Statuses**. The README's feature line now lists the filters.
