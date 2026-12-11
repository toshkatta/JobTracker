# 01: Hash passwords with Argon2id and count their length in characters

**What to build:** Registering checks a password's length in UTF-16 units (`@Size(min = 8, max = 72)`), but bcrypt limits its input to 72 **bytes**, and Spring Security 7 refuses to hash anything longer. Any character outside ASCII takes 2 to 4 bytes, so a password the validation accepts can still fail. Probed against the local backend on 2026-12-11:

| Password | Characters | UTF-8 bytes | Answer |
|---|---|---|---|
| `e` × 40 | 40 | 40 | 201 |
| `é` × 36 | 36 | 72 | 201 |
| `é` × 37 | 37 | 74 | 401 "Authentication failed" / "Missing, invalid or expired access token" |

The 401 is misleading: the hashing fails, and the failure seems to reach the client through the protected `/error` route.

Follow NIST SP 800-63B Revision 4 (§3.1.1.2, password verifiers) and the OWASP Password Storage Cheat Sheet, within the scope the user chose (see Decisions). Hash with Argon2id, which has no 72-byte limit, and count length the way NIST says: "Each Unicode code point SHALL be counted as a single character when evaluating password length."

**Blocked by:** none

**Status:** ready-for-agent

- [ ] New passwords are hashed with Argon2id at OWASP's minimum: 19 MiB memory (m=19456), 2 iterations, 1 degree of parallelism. Spring Security's `Argon2PasswordEncoder` (it needs BouncyCastle) or the Password4j encoder, whichever fits; the parameters are named constants
- [ ] `users.password_hash` is wide enough for the encoded Argon2id string (about 97 characters with a 16-byte salt and 32-byte hash, against today's `VARCHAR(100)`): a new Flyway migration widens it, e.g. to `VARCHAR(255)`
- [ ] The password is normalized to Unicode NFC before hashing, on register and on login, so the same password typed on different systems matches (NIST §3.1.1.2: "SHOULD apply the Normalization Process for Stabilized Strings using the NFC normalization form")
- [ ] Registering accepts 8 to 128 characters, counted in Unicode code points after NFC normalization, through a custom constraint replacing `@Size` on `RegisterRequest.password`; a violation is the usual 400 "Validation failed" with an `errors[]` entry on `password`. 128 is above NIST's "SHOULD permit a maximum password length of at least 64 characters"
- [ ] The whole password is verified, never truncated (NIST: "SHALL verify the entire submitted password")
- [ ] Login keeps answering an unknown email and a wrong password identically, with the dummy hash now an Argon2id hash
- [ ] `RegisterRequest`'s schema description says "between 8 and 128 characters"; README's "Login does not reveal whether an email exists" bullet says Argon2id instead of BCrypt; the generated docs still pass `OpenApiDocsTest`
- [ ] Integration tests:
  - 37 × `é` (74 bytes) registers with 201 and then logs in
  - 128 code points registers; 129 is a 400 with an `errors[]` entry on `password`
  - 8 emoji (8 code points, 16 UTF-16 units) registers; 7 emoji (7 code points, 14 UTF-16 units) is a 400, which today's `@Size` would accept
  - registering with `é` decomposed (`e` + U+0301) and logging in with `é` precomposed succeeds

## Decisions

_Decided with the user on 2026-12-11. JobTracker is a portfolio project, so the NIST rules that are production hardening are out of scope:_

1. **No blocklist** of common or breached passwords, though NIST §3.1.1.2 says "SHALL compare the prospective secret against a blocklist".
2. **The minimum stays 8**, not NIST's 15 for a single-factor password.
3. **Rate limiting is not part of this.** The user will discuss it later; README's Known limitations keeps its entry.
4. **Existing hashes are not migrated.** Only local dev and test databases exist, and their data can be deleted: reset the local database (`docker compose down -v`) rather than keep `{bcrypt}` hashes behind a `DelegatingPasswordEncoder`. An old bcrypt hash simply fails to match, so its account can't log in until it is registered again.
5. **No composition rules, forced changes, hints or security questions**: NIST forbids them, and the backend has none today.

## Comments

JobTracker-UI mirrors these rules in its register form in its ticket `auth/09`, which waits for this one.
