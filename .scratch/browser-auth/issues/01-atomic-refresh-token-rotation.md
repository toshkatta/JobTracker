# 01: Atomic refresh token rotation

**What to build:** When the same refresh token is presented by two requests at the same moment, exactly one gets a new token pair. The other is treated as reuse: it gets 401, and the token's whole family is revoked. Today both can succeed. This applies to the existing body-based refresh, and the browser refresh (03) inherits it. Rotation keeps its order of checks (unknown → reject; already revoked → reuse; expired → reject without counting as reuse). The final "revoke this token" step becomes a single conditional update that only succeeds if the token is not yet revoked. If it changes nothing, another request won, which counts as reuse. A family revocation must survive the failed request, as it does today. See the spec's "Atomic rotation" decision.

**Blocked by:** None (can start immediately)

**Status:** done

- [x] An integration test fires two refreshes with the same token concurrently, released together. Exactly one gets 200 and the other gets 401.
- [x] After that race, the winner's new refresh token is also rejected with 401, which proves the family was revoked.
- [x] Expired tokens are still rejected with 401 without revoking the family.
- [x] All existing auth integration tests pass unchanged.
- [x] The README's Known limitations no longer lists the concurrent-refresh race.

## Comments

- Implemented: `RefreshTokenRepository.revokeIfNotRevoked` is the conditional update; 0 rows changed is treated as reuse. Tests: `AuthApiTest#refresh_sameTokenTwiceConcurrently_onlyOneSucceeds_andTheFamilyIsRevoked`, `RefreshTokenExpiryApiTest` (refresh TTL `PT0S`). "Without revoking the family" is not observable over HTTP (the expired token is the family's only live one), so the expiry test asserts the 401 and the code keeps the expiry check ahead of any revocation.
