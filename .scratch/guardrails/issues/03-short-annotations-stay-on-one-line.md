# 03: Keep a short annotation on one line in a long record component

**What to build:** When a record component's line is over 120 characters, the formatter wraps the arguments of its last annotation, one per line, even when that annotation is short. From `text-length/01`, before the workaround:

```java
    @Schema(description = "Company you applied to", example = "Acme", maxLength = 100) @NotBlank @TextLength(
        max = 100
    ) String company,
```

That ticket avoided it by writing `@Schema` over several lines, as the other fields already do, but any field with a long one-line `@Schema` hits it again. Fix it in `config/java-formatter.xml` so the formatter wraps the long annotation (`@Schema`) and leaves the short one whole.

Candidates to try: `alignment_for_arguments_in_annotation` (now `48`) and `alignment_for_record_components` (now `16`). If no setting gives that result, say so here and add one line to CODING_STANDARDS.md instead: write `@Schema` over several lines when it doesn't fit beside a field's other annotations.

API clients see no change.

**Blocked by:** none

**Status:** ready-for-agent

- [ ] The snippet above, written on one line and run through `./mvnw spotless:apply`, keeps `@TextLength(max = 100)` whole
- [ ] `./mvnw spotless:apply` on the current tree changes nothing else, or the changes are shown in the pull request and look right to the developer
- [ ] If no setting works: the CODING_STANDARDS.md line, and a Comment here listing the settings tried

## Comments

Written on 2026-12-12 in the retro of `text-length/01`. The developer's standing rule is that odd formatter output is fixed in `java-formatter.xml`, not worked around in the code.

Added on 2026-12-12, in the formatting check behind `04`: method parameters wrap the same way. A long `@Parameter` stays whole, and the short annotation after it is split, as in `WebAuthController.refresh` and `logout` (`@CookieValue(` / `name = …,` / `required = false` / `) @Nullable String refreshToken`) and `JobApplicationController.list` (`@RequestParam(` / `required = false` / `) JobApplicationStatus status`). Whatever fixes record components should fix these too; check `alignment_for_parameters_in_method_declaration` as well, and reformat those three.
