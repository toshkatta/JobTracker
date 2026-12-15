# Single-use Refresh Tokens in Token Families

Each login starts a **Token Family**. Every **Rotation** uses up the presented **Refresh Token** and issues the next one in the same family, through one conditional update, so of two concurrent refreshes exactly one wins. **Token Reuse** (presenting a used token, including losing that race) is treated as theft and revokes the whole family, so a thief and the **User** both have to log in again, and the **User** notices. Tokens are random 256-bit values stored only as SHA-256 hashes.

Rows are deleted a family at a time: a daily job deletes a family once its newest token has expired, used tokens included. A used token's row is what lets the server recognise **Token Reuse**; deleting it while a newer token in its family is still valid would turn a stolen token into a plain `401` that leaves the family alive.

## Considered Options

- **Reusable refresh tokens**: simpler, but a stolen token works silently until it expires.
- **Treating the loser of a race as a harmless retry**: kinder to two browser tabs refreshing at once, but indistinguishable from a thief racing the **User**. Rejected: browser clients are expected to coordinate refreshes across tabs instead.
- **Deleting each token at its own expiry**: drops the rows **Token Reuse** detection needs (above).
- **Keeping rows for an extra grace period**: more rows for no detection the family rule doesn't already give. Chosen against on 2026-12-11.
