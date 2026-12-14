# 02: Check that test helpers sit above the tests

**What to build:** CODING_STANDARDS.md says "Helpers sit above the tests in a test class, below the fields and `@BeforeEach`". The rule is mechanical, but only the reviewer checks it: in `text-length/01` two new helpers went between tests and were caught in review. A script checks it instead, in the pre-commit hook and in CI.

The rule as the script checks it: in a class under `src/test/java`, no method other than a test sits after the first method annotated `@Test` or `@ParameterizedTest`. Match those annotations exactly: `@TestConfiguration` (in `ResponseMatchesDocs`, `UnexpectedErrorApiTest`) is not a test.

API clients see no change.

**Blocked by:** none

**Status:** done

- [x] A script (e.g. `config/check-test-layout.sh`, `#!/usr/bin/env bash`, executable) checks every `*.java` under `src/test/java`, prints each method out of place as `file:line: name`, and exits 1 when there is any. Nested classes and records count as fields, not helpers
- [x] `.githooks/pre-commit` runs it next to the migration check, with a message pointing to the rule in CODING_STANDARDS.md
- [x] `.github/workflows/ci.yml` runs it as a step before the build, so a clone without the hooks is still checked
- [x] Today's one break is fixed: `OpenApiDocsTest.errorResponses`, a `@MethodSource` provider after the tests, moves above them (a provider is a helper)
- [x] CODING_STANDARDS.md: the rule stays, saying the pre-commit hook and CI check it, so the reviewer can skip it
- [x] Checked by hand: a private method added after a test fails the hook with its file and line; the current tree passes

## Comments

Written on 2026-12-12 in the retro of `text-length/01`. Checkstyle's `DeclarationOrder` orders by modifier and kind, not by annotation, so it can't express the rule; a script is the cheaper check.

Done on 2026-12-14. The script is awk inside bash: it follows brace depth with text blocks, comments and literals blanked out, so only the top-level class's methods count, and it follows an annotation wrapped over several lines to its closing parenthesis. Checked against the tree: it counts 142 tests, the same as the `@Test` and `@ParameterizedTest` lines; the first draft read a wrapped `@ValueSource(` as a method and flagged six parameterized tests. CI's "Scripts executable" step now covers `config/*.sh` too.
