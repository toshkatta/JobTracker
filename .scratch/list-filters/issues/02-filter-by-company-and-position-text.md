# 02: Filter by company and position text

**What to build:** `company`, `position` and `q` narrow the list to **Job Applications** whose company, position, or either, contains the text, ignoring case. See `../spec.md`, "Implementation Decisions", "Text filters".

**Blocked by:** 01 (Filter by several Statuses)

**Status:** ready-for-agent

- [ ] `company`, `position` and `q` in the filter record, trimmed, an empty value meaning no filter, more than 100 code points a `400` naming the parameter (`maxLength: 100` in the docs)
- [ ] One Specification for "contains, ignoring case", used by all three; `%`, `_` and the escape character match literally
- [ ] API docs: each parameter with its meaning and limit
- [ ] README: the three in the endpoint table's query
- [ ] Tests: a match in the middle of the text and in another case; `%` and `_` matched literally; an accented letter not matching its plain one; whitespace only; exactly 100 code points (emoji included) accepted and 101 a `400`; `q` matching company and position; `q` with `company` ANDed
