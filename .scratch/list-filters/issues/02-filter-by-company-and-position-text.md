# 02: Filter by company and position text

**What to build:** `company`, `position` and `q` narrow the list to **Job Applications** whose company, position, or either, contains the text, ignoring case. See `../spec.md`, "Implementation Decisions", "Text filters".

**Blocked by:** 01 (Filter by several Statuses)

**Status:** done

- [x] `company`, `position` and `q` in the filter record, trimmed, an empty value meaning no filter, more than 100 code points a `400` naming the parameter (`maxLength: 100` in the docs)
- [x] One Specification for "contains, ignoring case", used by all three; `%`, `_` and the escape character match literally
- [x] API docs: each parameter with its meaning and limit
- [x] README: the three in the endpoint table's query
- [x] Tests: a match in the middle of the text and in another case; `%` and `_` matched literally; an accented letter not matching its plain one; whitespace only; exactly 100 code points (emoji included) accepted and 101 a `400`; `q` matching company and position; `q` with `company` ANDed

## Comments

2026-12-15, implementation: a text over 100 code points gets the same `400` as a request body's: `Validation failed`, with an `errors` entry naming the parameter and `length must be at most 100 characters`. The length is counted on the text as sent, surrounding whitespace included, so the server refuses exactly what `maxLength: 100` refuses; the query trims afterwards. The database lowers both the field and the text, so Java and PostgreSQL never disagree on a letter's lower case ("ZÜRICH" matches "Zürich", tested).

2026-12-15, review: left as they are, with the reason. Whitespace is Java's (`strip()`): a non-breaking space is text, not whitespace, so `company=%C2%A0` filters for it. Case is ignored by `lower()`, not full case folding: "STRASSE" doesn't match "straße"; the spec asks only for case, and the out-of-scope list rules out fuzzier search. The 100 limit stays a literal in `JobApplicationRequest`: sharing the filter's constant would tie the stored fields to a query parameter.
