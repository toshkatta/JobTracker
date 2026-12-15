# Another User's data answers 404, not 403

A **User** asking for another **User**'s **Job Application** or **Note** gets the same `404` as for one that doesn't exist. Every repository query includes the owner (`findByIdAndOwnerId`, the list's `ownedBy` condition), so another **User**'s row is never loaded at all, and no code path can forget a separate permission check.

## Considered Options

- **`403 Forbidden`**: the conventional answer, but it confirms that the id exists, so ids could be probed. Rejected: telling a **User** "this exists but isn't yours" helps no legitimate client.
