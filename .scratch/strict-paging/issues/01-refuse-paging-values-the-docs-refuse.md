# 01: Refuse paging values the docs refuse

**What to build:** `/docs` says `page` is an integer of at least 0 and `size` an integer of at least 1, and the README says `size` is at most 100. The list answers every other value with a `200` instead, read some other way. Probed on 2026-12-15 against `GET /api/job-applications`:

| Sent | Answer | `page` in the body |
|---|---|---|
| `page=-1`, `page=five`, `page=0x1F`, `page=3000000000` | `200` | `number: 0` |
| `size=0`, `size=-5`, `size=five`, `size=0x1F`, `size=3000000000` | `200` | `size: 20` |
| `size=500` | `200` | `size: 100` |

Every filter parameter already answers a value its schema refuses with a `400` naming it (list-filters 02–05). `page` and `size` follow the same rule: a client that sends a mistake sees it, instead of a page it didn't ask for.

API clients: a client whose types come from `/docs` sends none of these values and sees no change, and it gains `maximum: 100` on `size`. A client that sends one by hand gets a `400` where it got the default page before.

**Blocked by:** none. The `LENIENT_PAGING` exemption it removes arrives with the list-filters retro (#63); start after that merges.

**Status:** ready-for-agent

- [ ] `page` is a whole number in decimal, 0 or more; `size` a whole number in decimal, 1 to 100. A value that isn't one (`five`, `0x1F`, `1.5`, ` 5`, past `int32`) is the conversion `400` the filters give, `Failed to convert 'page' with value: 'five'`; one out of range is a `Validation failed` `400` with one `errors` entry naming the parameter, as `salaryMin=-1` gets. Probe both before writing the tests' expected bodies
- [ ] An empty value (`page=`, `size=`) still means left out, as for every filter
- [ ] API docs: `size` gains `maximum: 100`; `page` and `size` keep their `minimum`, `default` and descriptions, plus a sentence each that any other value is a `400`
- [ ] `OpenApiDocsTest`: drop the `LENIENT_PAGING` exemption, and have its generated values include `maximum + 1`, so `page` and `size` are checked like every other query parameter
- [ ] Tests: `page=0` and `size=100` accepted; `page=-1`, `size=0` and `size=101` each a `400` naming the parameter; an unreadable value for each a `400`; sorting and the filters still page as before

## Comments

Decided with the user on 2026-12-15, in the list-filters retro: refuse, rather than keep the fallback and describe it. The fallback can't be stated in JSON Schema, so the docs' `minimum` would keep telling every validator something the server doesn't enforce; refusing makes `/docs` true as written.

Spring Data's resolver swallows a value it can't read and uses its default before the controller runs; the strict editors in `config/RequestParameterBinding` don't reach it, as it parses `page` and `size` itself.
