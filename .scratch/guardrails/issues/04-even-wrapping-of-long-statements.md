# 04: Wrap long conditions, chains, ternaries and switches evenly

**What to build:** Long statements of a few kinds come out of the formatter unevenly wrapped. The code has avoided most of them so far by keeping lines short; `guardrails/01` rewrote a `while` loop to dodge the first one. Fix them in `config/java-formatter.xml` so each wraps into the target shape below.

Each "now" is the real output of `./mvnw spotless:apply` on the line written unwrapped (a probe file under `src/test`, 2026-12-12).

1. **`if` / `while` conditions.** The condition sits +2 inside the parentheses where `for`, `try` and `catch` use +4. It packs operands up to the line limit, then indents the rest by 8.

   ```java
   // now
   while (
     line < committedLines.size() && line < servedLines.size()
         && committedLines.get(line).equals(servedLines.get(line))
   ) {
   // target: one operand per line once it wraps
   while (
       line < committedLines.size()
           && line < servedLines.size()
           && committedLines.get(line).equals(servedLines.get(line))
   ) {
   ```

   Candidates: `alignment_for_logical_operator` (now `16`, wrap where necessary) and whatever sets the indent inside `parentheses_positions_in_if_while_statement=separate_lines_if_wrapped`. The same operand rule applies to a long `return a && b && c`, which wraps only the last operand now.

2. **A `for` header.** The wrap mixes its three parts: `int index = 0; index < a.size() && index < b.size()` on one line, then `&& c.isEmpty(); index++`. Target: the init, condition and update each on their own line. Candidate: `alignment_for_expressions_in_for_loop_header` (now `0`, never wrap).

3. **Ternaries.** In an assignment only the `:` wraps, so the `?` branch stays at the end of the condition's line. `OpenApiConfig.sharedErrorResponses` shows the target: the condition, then `? …` and `: …` each on their own line. Candidates: `alignment_for_conditional_expression` (now `80`) and `wrap_before_conditional_operator`.

4. **Call chains.** A chain fills its first line and wraps only the call that doesn't fit:

   ```java
   // now
   return committedLines.stream().filter(entry -> !entry.isBlank()).map(String::trim)
       .collect(Collectors.groupingBy(entry -> entry.substring(0, 1)));
   // target: once a chain wraps, every call after the first on its own line, as ResponseEntity.ok() chains already are
   return committedLines.stream()
       .filter(entry -> !entry.isBlank())
       .map(String::trim)
       .collect(Collectors.groupingBy(entry -> entry.substring(0, 1)));
   ```

   The same setting puts a chain that starts mid-argument on its own line. `OpenApiConfig` (the `WWW-Authenticate` header) has today's one case: `HttpHeaders.WWW_AUTHENTICATE, new Header()` and then `.description(…)` below. Target: each argument on its own line, so the chain starts its own line. Candidates: `alignment_for_selector_in_method_invocation` (now `16`), `alignment_for_arguments_in_method_invocation` (now `16`).

5. **`switch`.** `case` lines sit at the same indent as `switch`, and the closing `};` lines up with them. The arrow body wraps by +2. Target: cases +2 inside the switch, a wrapped arrow body +4 under its case. Candidate: `indent_switchstatements_compare_to_switch` (now `false`). The code has no `switch` yet, so the change touches no files today.

Short annotations wrapped inside a long parameter or record component belong to `03`, not here.

API clients see no change.

**Blocked by:** none

**Status:** ready-for-agent

- [ ] Each "now" above, written on one line in a probe file and run through `./mvnw spotless:apply`, comes out in its target shape; the probe is deleted afterwards
- [ ] `./mvnw spotless:apply` on the current tree: every file it changes is in the pull request and looks right to the developer. Expected: `OpenApiConfig`'s `WWW-Authenticate` header, and any chain or condition that wrapped unevenly
- [ ] Where no setting gives the target, a Comment here lists the settings tried, and CODING_STANDARDS.md gets one line saying how to write that construct by hand
- [ ] Unwrapped code (lines under 120 characters) is unchanged: no setting may wrap a line that fits

## Comments

Written on 2026-12-12, after `guardrails/01`. The formatter wrapped that ticket's `while` condition as in item 1, and the loop was rewritten to fit on one line instead. The developer asked for a general check of the formatter's output, and for a ticket fixing it outside that pull request. The developer's standing rule is that odd formatter output is fixed in `java-formatter.xml`, not worked around in the code.
