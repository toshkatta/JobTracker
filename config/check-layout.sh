#!/usr/bin/env bash
# The order of a class's methods, by two rules from CODING_STANDARDS.md. Prints each method out of place as
# file:line: name. Only methods of a top-level class count; nested classes and records are fields, and their methods
# are skipped.
#   tests:   helpers sit above the tests ("Tests"): in a class under src/test/java, every method after the first
#            @Test or @ParameterizedTest is itself a test.
#   private: public methods first, private helpers at the bottom ("Class layout"): in a class under src/main/java, every
#            method after the first private one is itself private.
#
# With no arguments, checks both. Pass a rule and a folder to check one folder by one rule. After changing this script,
# run the command of CI's "Layout examples" step: it compares the output for each folder under config/layout-examples
# with the expected.txt there. A new shape gets an example.
set -euo pipefail

cd "$(dirname "$0")/.."

# check RULE FOLDER: prints what is out of place, and exits 1 when anything is.
check() {
  local rule=$1 files
  mapfile -d '' files < <(find "$2" -name '*.java' -print0 | sort -z)

  # The awk program sits in single quotes, so a quote inside it is written \047.
  awk -v rule="$rule" '
  # How many times a single-character pattern occurs in s.
  function count(s, pattern) { return gsub(pattern, "", s) }

  FNR == 1 { depth = 0; annotation_parens = 0; in_initializer = 0; in_comment = 0; in_text_block = 0 }
  FNR == 1 { seen = 0; pending_test = 0 }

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
    depth += count(line, "[{]") - count(line, "[}]")

    # A second top-level class in the file starts its own order.
    if (start_depth > 0 && depth == 0) seen = 0

    # The rest of an annotation wrapped over several lines, up to its closing parenthesis.
    if (annotation_parens > 0) {
      annotation_parens += count(line, "[(]") - count(line, "[)]")
      next
    }

    # Depth 1 is the top-level class body: anything deeper is inside a method, an initializer or a nested class.
    if (start_depth != 1) next

    # The rest of a field initializer wrapped over several lines, up to its semicolon.
    if (in_initializer) {
      if (line ~ /;[ \t]*$/) in_initializer = 0
      next
    }

    # A member of the top-level class: its annotations, then its declaration, on one line or several.
    if (line ~ /@(Test|ParameterizedTest)([^A-Za-z0-9_$.]|$)/) pending_test = 1

    # Drop the leading annotations. One whose arguments hold parentheses, or go on to the next line, stays, and the
    # next test follows it to its end.
    while (match(line, /^[ \t]*@[A-Za-z0-9_$.]+(\([^()]*\))?/) && substr(line, RLENGTH + 1) !~ /^[ \t]*\(/) {
      line = substr(line, RLENGTH + 1)
    }
    if (line ~ /^[ \t]*@/) {
      annotation_parens = count(line, "[(]") - count(line, "[)]")
      next
    }
    if (line ~ /^[ \t]*$/ || line ~ /^[ \t]*[)]/) next

    # A method declaration has a name followed by "(" and no "=" before its body; a field has "=" or no "(".
    declaration = line
    sub(/\{.*/, "", declaration)
    if (declaration ~ /(^|[^A-Za-z0-9_$])(class|interface|enum|record)[ \t]/) {
      pending_test = 0
      next
    }
    if (declaration ~ /=/ || declaration !~ /[A-Za-z0-9_$][ \t]*\(/) {
      if (declaration ~ /=/ && line !~ /[;{][ \t]*$/) in_initializer = 1
      pending_test = 0
      next
    }

    match(declaration, /[A-Za-z0-9_$]+[ \t]*\(/)
    name = substr(declaration, RSTART, RLENGTH)
    sub(/[ \t]*\($/, "", name)
    # A constructor has no return type before its name. It sits above the methods (Checkstyle checks that), so a
    # private one, as in a class of static methods, opens no section.
    constructor = (declaration ~ /^[ \t]*((public|protected|private)[ \t]+)?[A-Za-z0-9_$]+[ \t]*\(/)
    if (rule == "private" && constructor) { pending_test = 0; next }
    # A method opens the section of the rule (the tests, the private helpers) or, once it is open, belongs to it.
    in_section = (rule == "tests") ? pending_test : (declaration ~ /(^|[ \t])private[ \t]/)
    if (in_section) seen = 1
    else if (seen) { printf "%s:%d: %s\n", FILENAME, FNR, name; found = 1 }
    pending_test = 0
  }

  END { exit found }
' "${files[@]}"
}

if (($# > 0)); then
  check "$@"
  exit
fi

status=0
check tests src/test/java || {
  status=$?
  echo "Move each method above the first test: helpers sit above the tests (CODING_STANDARDS.md, \"Tests\")." >&2
}
check private src/main/java || {
  status=$?
  echo "Move each method above the first private one: private helpers sit at the bottom (CODING_STANDARDS.md," \
    "\"Class layout\")." >&2
}
exit "$status"
