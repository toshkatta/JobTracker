# 01: Delete Token Families once their newest token has expired

**What to build:** Refresh tokens are never deleted, so `refresh_tokens` grows by one row per login and per **Rotation**, forever (README, "Known limitations"). A scheduled job should delete them once they are of no use.

The unit of deletion is the **Token Family**, not the token. **Token Reuse** detection needs a used token's row: when a stolen, already-used token comes back, the server finds it revoked and revokes its whole family. Deleting each token at its own expiry would drop that row while a newer token of the family is still valid, and the thief would get a plain 401 that leaves the family alive. Once a family's newest token has expired, no token in it can be used, so its rows can all go. The user chose this rule on 2026-12-11, over deleting each token at expiry and over keeping rows for an extra grace period.

API clients see no change: an expired token answers the same 401 whether its row exists or not.

**Blocked by:** none

**Status:** done

- [x] `RefreshTokenService` deletes every row of each family whose newest `expires_at` is at or before a given instant, in one statement, and returns how many rows it deleted. "At or before" matches `RefreshToken.isExpired`. A family with any token still valid keeps all its rows, used and revoked ones included
- [x] A scheduled job calls it with the current time and logs the count at INFO. The schedule is a cron in configuration (`app.jwt.refresh-cleanup-cron`), daily at 03:00 UTC by default (`zone = "UTC"`). Two instances running it at once are harmless, since the delete is idempotent
- [x] `application-test.properties` sets the cron to `-` (Spring's "disabled"), so the job never fires during a test; the tests call it directly
- [x] README: drop "Expired refresh tokens are not cleaned up yet" from "Known limitations"; add a "Design decisions" bullet saying whole families are deleted once their newest token expires, so Token Reuse detection keeps working
- [x] Tests, in a new `RefreshTokenCleanupTest` extending `AbstractIntegrationTest`. No endpoint can tell a deleted row from an expired one, so these tests call the job with a chosen instant and count rows through `RefreshTokenRepository`, an exception to CODING_STANDARDS' black-box rule that the class comment states. Tokens are still created through the endpoints (login, refresh):
  - a family whose newest token has expired is deleted, used tokens included
  - a family with a used token past its expiry and a newest token still valid keeps every row (pick the instant between the two `expires_at` values, read from the repository), and presenting that used token over HTTP still revokes the family: the newest token then answers 401
  - another family that hasn't expired is untouched by the same run

## Comments

Written on 2026-12-11 after error-contract. Checked while writing it:

- `refresh_tokens` has an index on `family_id` and none on `expires_at`. The delete groups the whole table by family once a day, which is fine at this size; add an index only if a probe shows the delete is slow.
- The app has no `@EnableScheduling` yet, so this ticket adds it.
- `user_id` cascades on delete from `users`, and nothing references `refresh_tokens`, so deleting rows breaks no foreign key.

Decided on 2026-12-11 during implementation:

- A Rotation that commits in the same instant its old token expires can race the cleanup, which then deletes the old token's row and leaves the new token alone in its family. Left as is: the lost row belongs to a token that has already expired, the window is under a millisecond, and closing it would need locking the family on every refresh.
- `app.jwt.refresh-cleanup-cron` is not bound in `JwtProperties`: `@Scheduled` reads it through a placeholder, and Spring already refuses to start with a missing or invalid cron (probed: `Encountered invalid @Scheduled method 'deleteExpiredFamilies': Cron expression must consist of 6 fields`).
