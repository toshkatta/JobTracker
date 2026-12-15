# List filters

Status: ready-for-agent

## Problem Statement

`GET /api/job-applications` filters by one **Status** and nothing else. A client that sends several (`status=INTERVIEW&status=OFFER`) gets only the first one's **Job Applications**, and `status=INTERVIEW,OFFER` is a `400`. A **User** with many **Job Applications** can't find one by company, can't see what they applied to last month or what has gone stale, can't narrow by salary, and can't pull up the ones with an important **Note**. A client can only do any of this by fetching every page and filtering on its side.

## Solution

The list takes optional filters on most of its fields. Different filters combine with AND; several values for one filter combine with OR. A filter left out, or sent empty, doesn't narrow the list. A filter that can't be read, or that contradicts itself, is a `400` naming the parameter. Paging and sorting work as before, over the filtered list.

| Parameter | Matches |
|---|---|
| `status` (repeatable) | Any **Status** sent |
| `company`, `position` | The field contains the text, ignoring case |
| `q` | Company or position contains the text, ignoring case |
| `appliedOnFrom`, `appliedOnBefore` | **Applied On** in `[from, before)` |
| `updatedAtFrom`, `updatedAtBefore` | Last updated in `[from, before)` |
| `salaryMin`, `salaryMax` | Salary in `[min, max]`; a **Job Application** without one never matches |
| `hasImportantNote` | `true`: at least one important **Note**. `false`: none, including no **Notes** |

## User Stories

1. As a **User**, I want to see everything at **Interview** or **Offer** in one list, so that I see all my live chances together.
2. As a **User**, I want to find a **Job Application** by typing part of the company or position, in any case, so that I don't page through the list to find it.
3. As a **User**, I want to see what I applied to within a period, so that I can review, say, last month.
4. As a **User**, I want to see what hasn't changed since a date, so that I know what to follow up on.
5. As a **User**, I want to narrow the list to a salary range, so that I can compare the offers that matter.
6. As a **User**, I want to see the **Job Applications** with an important **Note**, so that what I flagged doesn't get lost.
7. As a **User**, I want to combine all of these, so that I can ask, say, for everything at **Interview** at a company with "bank" in its name that I applied to this year.
8. As a client developer, I want every filter in the OpenAPI document with its type, limits and meaning, so that generated client types include them and a mistake is caught before the request.
9. As a client developer, I want a mistaken filter answered with a `400` that names the parameter, so that I see the mistake instead of a silently wrong list.

## Implementation Decisions

- **Several values** travel as a repeated parameter, `status=INTERVIEW&status=OFFER`: OpenAPI's default for an array in the query (`style: form`, `explode: true`), which generated clients send without configuration. Spring also splits a comma-separated value, so `status=INTERVIEW,OFFER` works too; the parameter's description says so, as the docs describe what the server accepts. Duplicates change nothing. An empty value (`status=`) means no filter. An unknown **Status** is a `400`.
- **Text filters** (`company`, `position`, `q`): the field contains the text, ignoring case but not accents ("zurich" doesn't match "Zürich"). `%`, `_` and the escape character are matched literally, never as wildcards. Surrounding whitespace is trimmed, and a value that is then empty means no filter. Longer than 100 code points is a `400` (`maxLength: 100` in the docs, counted as the stored fields count, see the `text-length` spec), since nothing stored can contain it. `q` matches company or position, and combines with `company` and `position` by AND.
- **Time ranges** (`appliedOnFrom`/`appliedOnBefore`, `updatedAtFrom`/`updatedAtBefore`) take ISO-8601 instants with an offset (`2026-12-01T00:00:00Z`), never bare dates: **Applied On** is a moment in UTC, and only the client knows where the **User**'s day starts. Each range is half-open, `from <= value < before`, so back-to-back ranges neither overlap nor leave a gap. Either end may be left out. `from` later than `before` is a `400`; `from` equal to `before` is an empty range, not an error.
- **Salary range** (`salaryMin`, `salaryMax`): inclusive, whole numbers of 0 or more, as a salary is. When either is set, a **Job Application** without a salary doesn't match: it hasn't promised anything in the range. `salaryMin` above `salaryMax` is a `400`.
- **Important Note** (`hasImportantNote`): `true` matches a **Job Application** with at least one **Note** flagged important; `false` matches every other, including one with no **Notes**. Left out, no filter.
- **One seam**: the filters bind to one request record (`@ParameterObject`), validated with Bean Validation, so every `400` comes from the existing validation handler and names its parameter. The query is built from JPA Specifications, one per filter, ANDed with the owner check, replacing the derived `findByOwnerIdAndStatus`. Ticket 01 builds the seam; the others add a filter to it.
- **README**: the endpoint table's query list and an example with several filters; a "Design decisions" bullet: filters combine by AND, values of one filter by OR, ranges are half-open instants.

## Testing Decisions

- The HTTP API is the seam, as in `JobApplicationApiTest`: each filter is tested by what the list answers, with **Job Applications** on both sides of every edge, and ownership still holds (another **User**'s **Job Applications** never match).
- Edge values per filter: empty, at the limit and one past it, both ends of a range, an equal `from` and `before`, a contradicting pair.
- One test combines several filters with sorting and paging.
- `ResponseMatchesDocs` checks every response, `400`s included, against the docs, and `OpenApiSnapshotTest` shows each new parameter in `docs/openapi.json`.
- Probe the real `400` for each kind of mistake before writing its expected body.

## Out of Scope

- Accent-insensitive or full-text search, and ranking results by relevance.
- Filtering by `createdAt`, by **Note** text, or by a **Note**'s existence regardless of importance.
- Saved filters, and OR across different filters.
- How a client shows the filters. It belongs to each client.
