# 01: Count text length in Unicode code points

**What to build:** The API docs are OpenAPI 3.1, whose schemas are JSON Schema 2020-12, where `maxLength` counts Unicode code points. The server counts UTF-16 units instead (`@Size`), so a character outside the Basic Multilingual Plane, such as an emoji, counts as 1 in the docs and 2 on the server. A client that checks a request against the schema can send one the server refuses. Probed against the test backend on 2026-12-12:

| `company` | Code points | UTF-16 units | `maxLength` in `/docs` | Answer |
|---|---|---|---|---|
| `🚀` × 50 | 50 | 100 | 100 | 201 |
| `🚀` × 51 | 51 | 102 | 100 | 400, `errors[]`: `company` "size must be between 0 and 100" |

The same gap is on `position` (100) and note `content` (2000). `email` on registering (255) looked like it had it too, but doesn't (see Comments). The password has none: `@PasswordLength` already counts code points. PostgreSQL's `VARCHAR(n)` counts code points too (a `VARCHAR(100)` takes 100 emoji and refuses 101), so the columns need no migration.

Count these four fields in code points, as sent (no NFC normalization: the text is stored as sent), so the published `maxLength` is the limit the server enforces.

API clients: the server accepts more than before (up to 100 emoji in `company` instead of 50) and refuses nothing it accepts today. The `errors[]` entry for a field that's too long keeps its status, shape and `field`; only its `message` changes. A client that counts UTF-16 units itself stays stricter than the server.

**Blocked by:** none

**Status:** done

- [x] A `@TextLength(max = …)` constraint in `model/`, next to `@PasswordLength`, counts code points (`codePointCount`) without normalizing; its message is `length must be at most {max} characters`. It replaces `@Size` on `JobApplicationRequest.company` and `.position` (100), `NoteRequest.content` (2000) and `RegisterRequest.email` (255)
- [x] springdoc derives `maxLength` only from `@Size`, so each of the four fields sets it in `@Schema(maxLength = …)`, the way `RegisterRequest.password` does. `/docs` still shows `maxLength` 100, 100, 2000 and 255 on them; the `minLength: 0` that `@Size` added becomes `minLength: 1`, which springdoc derives from `@NotBlank` once `@Size` is gone
- [x] README, "Design decisions": one bullet saying text lengths, the password's included, count Unicode code points, so an emoji is one character, the way the OpenAPI document's `maxLength` and PostgreSQL count them. The field descriptions in `/docs` stay as they are
- [x] Tests, for each of the four fields:
  - exactly the limit in emoji is accepted (100 in `company`, which today's `@Size` refuses)
  - one emoji more is a 400 with an `errors[]` entry on that field whose message is `length must be at most <max> characters`
  - `email` is tested at its limit in ASCII instead (see Comments)
  - `OpenApiDocsTest` checks the four `maxLength` values, so dropping one from `@Schema` fails a test

## Comments

Decided with the user on 2026-12-12. They first asked for the docs to say that the 100-character limits count UTF-16 units, then chose to count code points instead. Documenting UTF-16 would leave the generated `maxLength` telling every schema validator something false, and every client would have to read the description and count in a way JSON Schema doesn't. They also chose to fix note `content` and `email` along with `company` and `position`, so all request text follows one rule.

`GLOSSARY.md` doesn't change, and no ADR: the choice is easy to reverse.

Found while implementing it, on 2026-12-12: `email` never had the gap. Hibernate Validator's `@Email` matches both the local part and the domain against character classes ending at `\uffff`, which Java's regex applies to code points, so no character outside the BMP matches. (Its `IDN.toASCII` step refuses emoji too, but lets through some, such as U+1D400; the regex is what refuses them all.) So a valid email holds no character outside the BMP, and its length is the same in UTF-16 units and code points. `@TextLength` replaces `@Size` there anyway, so every text field follows one rule; its test registers a 255-character ASCII email and refuses a 256-character one with the new message.

Corrected after merging, on 2026-12-12: the ticket said `minLength` would go away, but probing the rebuilt API's `/docs` showed `minLength: 1` on all four fields. `OpenApiDocsTest` now checks it.
