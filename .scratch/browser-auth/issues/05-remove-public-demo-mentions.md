# 05: Remove the "public demo" mentions

**What to build:** The docs no longer claim a public demo exists. The README's Known limitations and the comment in the prod profile configuration both say that `DOCS_ENABLED=true` is set "for a public demo". Reword both to describe only what `DOCS_ENABLED=true` does: it turns on the OpenAPI document and Swagger UI in the `prod` profile.

**Blocked by:** None (can start immediately)

**Status:** ready-for-agent

- [ ] A case-insensitive search for "public demo" across the README and source tree finds nothing.
- [ ] The README still says the docs are off in `prod` unless `DOCS_ENABLED=true`.
- [ ] The existing prod-profile test still passes.
