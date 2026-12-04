# The H1, H3 and H4 scan of commit-checks.sh: reads a `git diff -U0` and prints "<rule><TAB><path>:<line> <what>" for
# each suppression an added line brings. Only the paths matching ENVIRON["GATES_CODE_RE"] and not
# ENVIRON["GATES_TOOLING_RE"] are read; the patterns come through the environment because `awk -v` would interpret
# their backslashes. As awk has no `local`, the parameters of a function after those its callers pass are its locals.

BEGIN {
  # A directive only takes effect at the start of a comment: //, /*, a * line or <!--.
  COMMENT_START = "(//|/\\*+|^[ \t]*\\*|<!--)[ \t]*"
}

function report(rule, what) {
  printf "%s\t%s:%d %s\n", rule, path, line_number, what
}

# The text after the directive the last match() found.
function after_match(text) {
  return substr(text, RSTART + RLENGTH)
}

function check_typescript_directives(text, description) {
  if (match(text, COMMENT_START "@ts-(ignore|nocheck)"))
    report("H3", "@ts-ignore or @ts-nocheck")

  if (!match(text, COMMENT_START "@ts-expect-error"))
    return

  description = after_match(text)
  sub(/\*\/.*$/, "", description)
  gsub(/^[ \t:]+|[ \t]+$/, "", description)

  if (path !~ /(^|\/)__tests__\//)
    report("H3", "@ts-expect-error outside __tests__/")
  else if (length(description) < 3)
    report("H3", "@ts-expect-error without a description")
}

function check_exclusions(text, coverage, formatting, duplication) {
  coverage = "(v8|c8|istanbul|node:coverage)[ \t]+ignore"
  formatting = "prettier-ignore"
  duplication = "jscpd:ignore-(start|end)"

  if (match(text, COMMENT_START "(" coverage "|" formatting "|" duplication ")"))
    report("H4", "coverage, formatting or duplication exclusion")
}

function check_lint_suppressions(text, rest) {
  if (match(text, COMMENT_START "ast-grep-ignore")) {
    rest = after_match(text)

    if (rest !~ /^:[ \t]*[A-Za-z0-9_-]+([ \t]*,[ \t]*[A-Za-z0-9_-]+)*[ \t]+--[ \t]*[^ \t*]/)
      report("H1", "ast-grep suppression without a rule id and a -- reason")
  }

  if (match(text, COMMENT_START "(eslint|oxlint)-disable(-next-line|-line)?([ \t]|\\*/|-->|$)")) {
    # Back one character: the match ends on the space, or the end of the comment, that follows the directive.
    rest = substr(text, RSTART + RLENGTH - 1)

    if (rest !~ /^[ \t]+[@A-Za-z0-9_\/.-]+([ \t]*,[ \t]*[@A-Za-z0-9_\/.-]+)*[ \t]+--[ \t]*[^ \t*]/)
      report("H1", "lint suppression without a rule name and a -- reason")
  }
}

# A file header: the path of the new side, and whether its lines are read.
/^\+\+\+ / {
  path = substr($0, 5)
  sub(/^b\//, "", path)
  reading = (path ~ ENVIRON["GATES_CODE_RE"]) && (path !~ ENVIRON["GATES_TOOLING_RE"])
  next
}

# A hunk header, "@@ -<old> +<start>[,<count>] @@": the added lines that follow are numbered from <start>.
/^@@ / {
  split($3, new_side, ",")
  line_number = substr(new_side[1], 2) - 1
  next
}

/^\+/ {
  line_number++

  if (!reading)
    next

  added = substr($0, 2)
  check_typescript_directives(added)
  check_exclusions(added)
  check_lint_suppressions(added)
}
