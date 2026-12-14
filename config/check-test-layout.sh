#!/usr/bin/env bash
# Helpers sit above the tests (CODING_STANDARDS.md, "Tests"): in a class under src/test/java, every method after the
# first @Test or @ParameterizedTest is itself a test. Prints each method out of place as file:line: name.
# Only methods of the top-level class count; nested classes and records are fields, and their methods are skipped.
set -euo pipefail

cd "$(dirname "$0")/.."

find src/test/java -name '*.java' -print0 | sort -z | xargs -0 awk '
  FNR == 1 { depth = 0; annotation_parens = 0; in_comment = 0; in_text_block = 0; seen_test = 0; pending_test = 0 }

  {
    line = $0

    # Blank out what can hold a brace or an annotation without being code: text blocks, comments, literals.
    if (in_text_block) {
      if (index(line, "\"\"\"") == 0) next
      line = substr(line, index(line, "\"\"\"") + 3)
      in_text_block = 0
    }
    if (in_comment) {
      if (index(line, "*/") == 0) next
      line = substr(line, index(line, "*/") + 2)
      in_comment = 0
    }
    gsub(/\/\*([^*]|\*+[^*\/])*\*+\//, " ", line)
    gsub(/"([^"\\]|\\.)*"/, "\"\"", line)
    gsub(/\047([^\047\\]|\\.)+\047/, "\047\047", line)
    sub(/\/\/.*/, "", line)
    if (index(line, "\"\"\"") > 0) {
      line = substr(line, 1, index(line, "\"\"\"") - 1)
      in_text_block = 1
    }
    if (index(line, "/*") > 0) {
      line = substr(line, 1, index(line, "/*") - 1)
      in_comment = 1
    }

    start_depth = depth
    depth += gsub(/\{/, "{", line) - gsub(/\}/, "}", line)

    # The arguments of an annotation wrapped over several lines, up to its closing parenthesis.
    if (annotation_parens > 0) {
      annotation_parens += gsub(/\(/, "(", line) - gsub(/\)/, ")", line)
      next
    }
    if (start_depth != 1) next

    # A member of the top-level class: its annotations, then its declaration, on one line or several.
    if (line ~ /@(Test|ParameterizedTest)([^A-Za-z0-9_$.]|$)/) pending_test = 1
    while (match(line, /^[ \t]*@[A-Za-z0-9_$.]+(\([^()]*\))?/) && substr(line, RLENGTH + 1) !~ /^[ \t]*\(/) {
      line = substr(line, RLENGTH + 1)
    }
    if (line ~ /^[ \t]*@/) {
      annotation_parens = gsub(/\(/, "(", line) - gsub(/\)/, ")", line)
      next
    }
    if (line ~ /^[ \t]*$/ || line ~ /^[ \t]*[)]/) next

    if (line ~ /(^|[^A-Za-z0-9_$])(class|interface|enum|record)[ \t]/ || line ~ /=/ || line !~ /[A-Za-z0-9_$][ \t]*\(/) {
      pending_test = 0
      next
    }

    match(line, /[A-Za-z0-9_$]+[ \t]*\(/)
    name = substr(line, RSTART, RLENGTH)
    sub(/[ \t]*\($/, "", name)
    if (pending_test) seen_test = 1
    else if (seen_test) { printf "%s:%d: %s\n", FILENAME, FNR, name; found = 1 }
    pending_test = 0
  }

  END { exit found }
' || {
  echo "Move each method above the first test: helpers sit above the tests (CODING_STANDARDS.md, \"Tests\")." >&2
  exit 1
}
