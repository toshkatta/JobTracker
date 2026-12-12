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

**Status:** done

- [ ] The snippet above, written on one line and run through `./mvnw spotless:apply`, keeps `@TextLength(max = 100)` whole (no setting does: see the last Comment)
- [x] `./mvnw spotless:apply` on the current tree changes nothing else, or the changes are shown in the pull request and look right to the developer
- [x] If no setting works: the CODING_STANDARDS.md line, and a Comment here listing the settings tried

## Comments

Written on 2026-12-12 in the retro of `text-length/01`. The developer's standing rule is that odd formatter output is fixed in `java-formatter.xml`, not worked around in the code.

Added on 2026-12-12, in the formatting check behind `04`: method parameters wrap the same way. A long `@Parameter` stays whole, and the short annotation after it is split, as in `WebAuthController.refresh` and `logout` (`@CookieValue(` / `name = …,` / `required = false` / `) @Nullable String refreshToken`) and `JobApplicationController.list` (`@RequestParam(` / `required = false` / `) JobApplicationStatus status`). Whatever fixes record components should fix these too; check `alignment_for_parameters_in_method_declaration` as well, and reformat those three.

Implemented on 2026-12-12: none of the settings tried gives the target, so CODING_STANDARDS.md now says to write a long `@Schema` or `@Parameter` over several lines. Each setting was tried on a probe of the snippet above plus the three parameters, with JDT 3.47 (Spotless 3.12.0):

- `alignment_for_arguments_in_annotation` `0`, `16`, `32`, `64`, `80`; `alignment_for_record_components` `48`, `80`; `wrap_outer_expressions_when_nested` `false`; `parentheses_positions_in_annotation` `common_lines` (keeps `@TextLength(` split and moves `)` up); `alignment_for_parameters_in_method_declaration` `48`: no change to which annotation is split.
- `alignment_for_annotations_on_field`, `_on_parameter`, `_on_local_variable` and `alignment_for_type_annotations` `16`, and `insert_new_line_after_annotation_on_parameter` `insert`: no effect on record components at all.
- The formatter seems to pick the split that needs the fewest new lines, so the short annotation loses. In methods, `alignment_for_annotations_on_parameter` `16` or `20` keeps every annotation whole by putting the long one on its own line, at the same indent as the parameters, where it reads like a parameter of its own. Records can't follow it either, so one hand-written shape for both was kept instead.

The three parameters now use that shape: `@Parameter(` / `description = …` / `) @CookieValue(name = REFRESH_COOKIE, required = false) @Nullable String refreshToken`.

A trap for the next formatter ticket (`04`): `./mvnw spotless:apply -DspotlessFiles=...` with an empty `target/spotless-index` reformatted the whole tree, not only the probe file. With `join_wrapped_lines=false`, breaks a trial setting added stay after the config is restored, so check `git status` after every trial and revert what it touched.
