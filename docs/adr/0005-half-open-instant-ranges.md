# List time ranges are half-open and take instants

The list's time filters (`appliedOnFrom`/`appliedOnBefore`, `updatedAtFrom`/`updatedAtBefore`) take ISO 8601 instants with an offset, never bare dates, and each range is half-open: `from <= value < before`. **Applied On** is a moment in UTC, and only the client knows where the **User**'s day starts, so the client turns "December" into two instants. Back-to-back ranges then neither overlap nor leave a gap.

## Considered Options

- **Bare dates**: friendlier to type, but the server would have to pick a time zone for the **User**'s day, and would pick wrong for some.
- **Inclusive ends**: "to 2026-12-31T23:59:59Z" misses the last second's fractions, and back-to-back ranges share their boundary.
