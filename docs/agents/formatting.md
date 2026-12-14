# Tuning the formatter

Spotless formats Java with the Eclipse formatter, configured in `config/java-formatter.xml`. When its output looks odd (uneven wrapping, a stray line break), the fix is a setting in that file, and the whole tree is reformatted with it in the same pull request. What no setting reaches is written down in CODING_STANDARDS.md, "Formatting Spotless can't fix".

## Trying a setting

1. Start from a clean `src` and `config` (`git status`), so the trial's changes are all that shows.
2. Write the shapes you're testing, unwrapped, into a throwaway class under `src/test/java`.
3. Change one value, run `./mvnw -q spotless:apply`, and read the throwaway class.
4. Read `git status` too: the run reformats every file, not just yours. `-DspotlessFiles=…` doesn't limit it while `target/spotless-index` is empty, after `clean` for one.
5. Undo with `git checkout -- src config`, delete the throwaway class, and try the next value.

Breaks a trial added stay after you undo the setting, because `join_wrapped_lines` is `false`: the formatter never rejoins lines. Step 5 is what removes them, not another `spotless:apply`.

Record the settings tried and what each did under the ticket's `## Comments`, so the next ticket doesn't repeat them.

## Reading the values

An `alignment_for_*` value is a wrap style plus flags:

| Value | Wrap style |
|---|---|
| 0 | never wrap |
| 16 | wrap where necessary |
| 32 | wrap first element, others where necessary |
| 48 | one element per line, once any wraps |
| 64 | wrap all, indent all but the first |
| 80 | wrap all except the first, if needed |

Flags add to it: 1 forces the wrap even when the line fits, 2 indents on the opening column, 4 indents by one. The repo wants one element per line once anything wraps, so most wrapping settings here are 48. Chains (`alignment_for_selector_in_method_invocation`) are 80, so a chain that fits stays on one line.
