#!/usr/bin/env bash
# Per-commit checks. Each rule, under the code the reports give it:
#
#   P1  a commit changes at most 400 lines under apps/mobile; files marked linguist-generated do not count
#   P3  the message is one Conventional Commits line: trailers may follow, a body or a Co-Authored-By may not
#   P8  move then change: a commit that moves a file changes nothing in it but its import paths
#   Q7  a fix commit adds or changes a test file, or carries a `Test-exempt: <reason>` trailer
#   H1  an eslint, oxlint or ast-grep suppression names its rule and gives a reason after `--`
#   H3  no @ts-ignore, no @ts-nocheck; @ts-expect-error only under __tests__/, with a description
#   H4  no `v8|c8|istanbul|node:coverage ignore`, no `prettier-ignore`, no `jscpd:ignore-start|end`
#
# H1, H3 and H4 read the lines a commit adds to script, style and markup files.
#
#   commit-checks.sh pre-commit              git hook: index vs HEAD (P1 P8 H)
#   commit-checks.sh commit-msg <file>       git hook: message + index (P3 Q7)
#   commit-checks.sh staged -m <message>     preview: every check on the index
#   commit-checks.sh commit <rev>            CI, calibration: one existing commit
#
# Environment: GATES_FORMAT=tsv prints one "check<TAB>status<TAB>detail" line per
# check; GATES_SKIP="P8 Q7" skips checks; GATES_P1_LIMIT overrides the limit;
# GATES_ATTR=worktree reads .gitattributes from the working tree (calibration).
set -uo pipefail
export LC_ALL=C
# Read-only: never refresh or lock the index as a side effect (git status, git diff).
export GIT_OPTIONAL_LOCKS=0

readonly P1_LIMIT=${GATES_P1_LIMIT:-400}
readonly TYPES='build|chore|ci|docs|feat|fix|perf|refactor|revert|style|test'
readonly SCOPE='[a-z0-9][a-z0-9._/-]*'
readonly HEADER_RE="^($TYPES)(\\($SCOPE(, ?$SCOPE)*\\))?!?: [^ ]"
readonly IGNORED_HEADER_RE='^(Merge |Revert "|(fixup|squash|amend)! )'
# What may follow the header: trailers only. `BREAKING CHANGE` is the one Conventional Commits footer without a dash.
readonly TRAILER_RE='^([A-Za-z][A-Za-z-]*|BREAKING CHANGE): .'
readonly TEST_RE='(^|/)(src/(test|androidTest)/.+\.(kt|java)|test_[^/]*\.py|[^/]*_test\.(py|go)|[^/]*\.(test|spec)\.[cm]?[jt]sx?)$'
readonly CODE_RE='\.(kt|kts|java|[cm]?[jt]sx?|css|scss|vue|svelte|html)$'
# The tooling of the checks, which only the owner edits: H1, H3 and H4 leave it out.
readonly TOOLING_RE='^(tools/weaver|tools/ci/commits|tools/ci/linters/markdown|tools/ci/linters/jvm)/'
readonly P1_SCOPE='apps/mobile/'

failures=()
fail() { failures+=("$1"$'\t'"$2"); }
record() { [[ ${GATES_FORMAT:-} == tsv ]] && printf '%s\t%s\t%s\n' "$1" "$2" "${3:-}"; }
skipped() { [[ " ${GATES_SKIP:-} " == *" $1 "* ]]; }

# ---------------------------------------------------------------- diff source
empty_tree=$(git hash-object -t tree /dev/null)
# git passes no argument telling a hook that the commit is an amend; the git
# process that runs the hook is our parent, so read its arguments (best effort).
amending() {
  local args
  args=$(ps -o args= -p "$PPID" 2>/dev/null) || return 1
  [[ " $args " == *" --amend "* ]]
}
setup_staged() {
  MODE=staged
  BASE=$(git rev-parse -q --verify HEAD) || BASE=$empty_tree
  if [[ $1 == hook ]] && amending; then BASE=$(git rev-parse -q --verify HEAD^1) || BASE=$empty_tree; fi
  ATTR=(--cached)
  [[ ${GATES_ATTR:-} == worktree ]] && ATTR=()
}
setup_commit() {
  MODE=commit
  TARGET=$(git rev-parse --verify "$1^{commit}") || exit 2
  BASE=$(git rev-parse -q --verify "$TARGET^1") || BASE=$empty_tree
  ATTR=(--source="$TARGET")
  [[ ${GATES_ATTR:-} == worktree ]] && ATTR=()
}
gdiff() {
  if [[ $MODE == staged ]]; then
    git -c core.quotePath=false diff --cached --no-ext-diff --no-textconv --no-color --ignore-submodules "$@" "$BASE"
  else
    git -c core.quotePath=false diff --no-ext-diff --no-textconv --no-color --ignore-submodules "$@" "$BASE" "$TARGET"
  fi
}
in_merge() { [[ $MODE == staged && -e $(git rev-parse --git-path MERGE_HEAD) ]]; }

# ------------------------------------------------------------------- P1 size
p1_size() {
  skipped P1 && return
  local -a paths=() sizes=()
  local rec a d p old
  while IFS= read -r -d '' rec; do
    IFS=$'\t' read -r a d p <<<"$rec"
    if [[ -z $p ]]; then IFS= read -r -d '' old; IFS= read -r -d '' p; fi
    [[ $a == - ]] && a=0
    [[ $d == - ]] && d=0
    paths+=("$p"); sizes+=($((a + d)))
  done < <(gdiff --numstat -z -M)
  local -A generated=()
  local path attr value
  if ((${#paths[@]})); then
    while IFS= read -r -d '' path && IFS= read -r -d '' attr && IFS= read -r -d '' value; do
      [[ $value == set || $value == true ]] && generated[$path]=1
    done < <(printf '%s\0' "${paths[@]}" | git check-attr "${ATTR[@]}" --stdin -z linguist-generated)
  fi
  local total=0 excluded=0 outside=0 i top=""
  for i in "${!paths[@]}"; do
    if [[ -n ${generated[${paths[i]}]:-} ]]; then
      excluded=$((excluded + sizes[i]))
    elif [[ ${paths[i]} != "$P1_SCOPE"* ]]; then
      outside=$((outside + sizes[i]))
    else
      total=$((total + sizes[i]))
      top+="${sizes[i]} ${paths[i]}"$'\n'
    fi
  done
  local detail="$total changed lines under $P1_SCOPE, limit $P1_LIMIT ($excluded generated and $outside outside the client not counted)"
  if ((total > P1_LIMIT)); then
    detail+="; largest: $(printf '%s' "$top" | sort -rn | head -3 | awk '{printf "%s%s (%s)", (NR>1?", ":""), $2, $1}')"
    fail P1 "$detail"; record P1 fail "$detail"
  else
    record P1 pass "$detail"
  fi
}

# ------------------------------------------------------- P8 move-then-change
# A moved file may differ from its source only in its import statements' module
# specifiers. JS/TS: each import or export-from statement is joined onto one line,
# its specifier blanked and its spacing normalized, and the statements are compared
# as a sorted list, so re-wrapping or re-ordering after a path change is accepted.
# Kotlin/Java: the package declaration is blanked and the import lines dropped, since
# a move to another package adds and removes imports as well as changing them.
normalize_imports() {
  case $1 in
    *.kt|*.kts|*.java)
      sed -E -e 's/^([[:space:]]*package[[:space:]]+)[A-Za-z0-9_.]+/\1_/' -e '/^[[:space:]]*import[[:space:]]/d' ;;
    *.py)
      sed -E -e 's/^([[:space:]]*from[[:space:]]+)[.A-Za-z0-9_]+([[:space:]]+import)/\1_\2/' \
             -e 's/^([[:space:]]*import[[:space:]]+)[.A-Za-z0-9_]+/\1_/' ;;
    *.ts|*.tsx|*.js|*.jsx|*.mjs|*.cjs|*.mts|*.cts)
      awk '
        function done_stmt() {
          gsub(/["\047][^"\047]*["\047]\)?[ \t;]*(\/[\/*].*)?$/, "\047\047", stmt)
          gsub(/[ \t]+/, " ", stmt); gsub(/,? ?\}/, " }", stmt); gsub(/\{ ?/, "{ ", stmt); sub(/^ /, "", stmt)
          print "A\t" stmt; stmt = ""; open = 0
        }
        {
          line = $0
          if (!open && (line ~ /^[ \t]*import([ \t]|\{|\*|"|\047)/ || line ~ /^[ \t]*export[ \t]+(\*|\{|type[ \t]*\{)/)) { open = 1; stmt = ""; n = 0 }
          if (open) {
            stmt = stmt " " line; n++
            if (line ~ /["\047][^"\047]*["\047]\)?[ \t;]*(\/[\/*].*)?$/ || (stmt !~ /from/ && stmt ~ /^ *export/ && line ~ /\}[ \t;]*$/)) done_stmt()
            else if (n > 200) { print "B\t" stmt; stmt = ""; open = 0 }
            next
          }
          code++
          printf "B\t%09d\t%s\n", code, line
        }
        END { if (open) print "B\t" stmt }' \
      | sed -E "s/((import|require|vi\.mock|vi\.importActual|vi\.importMock|jest\.mock)\([[:space:]]*)(['\"])[^'\"]*(['\"])/\1''/g" \
      | sort ;;
    *.css|*.scss)
      sed -E "s/^([[:space:]]*@import[[:space:]]+)(['\"])[^'\"]*(['\"])/\1''/" ;;
    *) cat ;;
  esac
}
p8_moves() {
  skipped P8 && return
  local meta old new osha nsha moved=0 bad=()
  while IFS= read -r -d '' meta; do
    IFS= read -r -d '' old; IFS= read -r -d '' new
    read -r _ _ osha nsha _ <<<"$meta"
    moved=$((moved + 1))
    [[ $osha == "$nsha" ]] && continue
    if ! cmp -s <(git cat-file blob "$osha" | normalize_imports "$new") \
                <(git cat-file blob "$nsha" | normalize_imports "$new"); then
      bad+=("$old -> $new")
    fi
  done < <(gdiff --raw -z -M --no-abbrev --diff-filter=R)
  if ((${#bad[@]})); then
    local detail="${#bad[@]} of $moved moved files also changed beyond import paths: ${bad[*]:0:3}"
    fail P8 "$detail"; record P8 fail "$detail"
  else
    record P8 pass "$moved moved files"
  fi
}

# ------------------------------------------ H1 H3 H4 patterns on added lines
h_patterns() {
  if skipped H; then return; fi
  local out
  out=$(set -o pipefail; gdiff -U0 -M --diff-filter=AMR --src-prefix=a/ --dst-prefix=b/ \
    | GATES_CODE_RE=$CODE_RE GATES_TOOLING_RE=$TOOLING_RE awk '
      function hit(rule, what) { printf "%s\t%s:%d %s\n", rule, path, n, what }
      /^\+\+\+ / { path = substr($0, 5); sub(/^b\//, "", path)
                   on = (path ~ ENVIRON["GATES_CODE_RE"]) && (path !~ ENVIRON["GATES_TOOLING_RE"]); next }
      /^@@ / { split($3, r, ","); n = substr(r[1], 2) - 1; next }
      /^\+/ { n++; if (!on) next; s = substr($0, 2)
        # A directive only takes effect at the start of a comment: //, /*, a * line or <!--.
        c = "(//|/\\*+|^[ \t]*\\*|<!--)[ \t]*"
        if (match(s, c "@ts-(ignore|nocheck)")) hit("H3", "@ts-ignore or @ts-nocheck")
        if (match(s, c "@ts-expect-error")) {
          rest = substr(s, RSTART + RLENGTH); sub(/\*\/.*$/, "", rest); gsub(/^[ \t:]+|[ \t]+$/, "", rest)
          if (path !~ /(^|\/)__tests__\//) hit("H3", "@ts-expect-error outside __tests__/")
          else if (length(rest) < 3) hit("H3", "@ts-expect-error without a description")
        }
        if (match(s, c "((v8|c8|istanbul|node:coverage)[ \t]+ignore|prettier-ignore|jscpd:ignore-(start|end))")) hit("H4", "coverage, formatting or duplication exclusion")
        if (match(s, c "ast-grep-ignore")) {
          rest = substr(s, RSTART + RLENGTH)
          if (rest !~ /^:[ \t]*[A-Za-z0-9_-]+([ \t]*,[ \t]*[A-Za-z0-9_-]+)*[ \t]+--[ \t]*[^ \t*]/)
            hit("H1", "ast-grep suppression without a rule id and a -- reason")
        }
        if (match(s, c "(eslint|oxlint)-disable(-next-line|-line)?([ \t]|\\*/|-->|$)")) {
          rest = substr(s, RSTART + RLENGTH - 1)
          if (rest !~ /^[ \t]+[@A-Za-z0-9_\/.-]+([ \t]*,[ \t]*[@A-Za-z0-9_\/.-]+)*[ \t]+--[ \t]*[^ \t*]/)
            hit("H1", "lint suppression without a rule name and a -- reason")
        }
      }') || { fail H "the added-line scan failed"; record H fail "scan failed"; return; }
  local rule
  for rule in H1 H3 H4; do
    local lines
    lines=$(printf '%s\n' "$out" | awk -F'\t' -v r="$rule" '$1 == r { print $2 }')
    if [[ -n $lines ]]; then
      local detail
      detail="$(printf '%s\n' "$lines" | wc -l) added line(s): $(printf '%s\n' "$lines" | head -3 | paste -sd';' -)"
      fail "$rule" "$detail"; record "$rule" fail "$detail"
    else
      record "$rule" pass
    fi
  done
}

# ----------------------------------------------------------- P3 and Q7 (message)
clean_message() { # stdin: raw message file; drops comments and everything below the scissors line
  sed '/^# -\{24\} >8 -\{24\}$/,$d' | git stripspace --strip-comments
}
p3_message() {
  skipped P3 && return
  local header=$1 message=$2
  if [[ $header =~ $IGNORED_HEADER_RE ]]; then record P3 pass "ignored: $header"; return; fi
  local detail=""
  if ! [[ $header =~ $HEADER_RE ]]; then
    detail="header is not '<type>(<scope>)!: <subject>' with type in $TYPES"
  elif ((${#header} > 100)); then
    detail="header is ${#header} characters, limit 100"
  elif [[ ${header#*: } =~ ^[A-Z][a-z] ]]; then
    detail="subject starts with a capitalized word"
  elif [[ $header == *. ]]; then
    detail="subject ends with a period"
  else
    # One line, and the trailers. A commit that needs a story is either too large, or the story belongs where it is
    # read: the pull request, a comment beside the code, or a guide. A commit body is read by nobody.
    local body
    body=$(printf '%s\n' "$message" | tail -n +2 | grep -v '^[[:space:]]*$' | grep -Ev "$TRAILER_RE" | head -1)
    [[ -n $body ]] && detail="the message has a body (\"$body\"): keep it to one line, or split the commit. Explain in the pull request, in a comment or in a guide, and keep trailers such as 'Test-exempt:' if you need one"
    # The history names the person who committed. A tool that co-signs the work claims a share of it.
    [[ -z $detail && $message =~ (^|$'\n')[Cc]o-[Aa]uthored-[Bb]y: ]] && detail="the message carries a Co-Authored-By trailer: commits are never co-signed, by a tool or by anyone else"
  fi
  if [[ -n $detail ]]; then fail P3 "$detail: $header"; record P3 fail "$detail: $header"; else record P3 pass; fi
}
q7_fix_test() {
  skipped Q7 && return
  local header=$1 message=$2
  if ! [[ $header =~ ^fix(\(|!|:) ]]; then record Q7 pass "not a fix"; return; fi
  local tests exempt
  tests=$(gdiff --name-only -z -M --diff-filter=AMR | tr '\0' '\n' | grep -E "$TEST_RE" | head -3 | paste -sd' ' -)
  if [[ -n $tests ]]; then record Q7 pass "$tests"; return; fi
  # A fix that no test can express (a visual alignment, a build setting) declares it.
  exempt=$(printf '%s\n' "$message" | git interpret-trailers --parse | sed -n 's/^Test-exempt: *//p' | head -1)
  if ((${#exempt} >= 10)); then record Q7 pass "exempt: $exempt"; return; fi
  fail Q7 "a fix commit adds or changes no test file (or declare 'Test-exempt: <reason>' as a trailer)"
  record Q7 fail "no test file"
}

# ---------------------------------------------------------------------- report
finish() {
  ((${#failures[@]})) || exit 0
  [[ ${GATES_FORMAT:-} == tsv ]] && exit 1
  {
    printf 'Commit checks failed:\n'
    local f
    for f in "${failures[@]}"; do printf '  %-3s %s\n' "${f%%$'\t'*}" "${f#*$'\t'}"; done
    printf 'Rules: the header of tools/ci/commits/commit-checks.sh. Only the user may bypass them, with --no-verify.\n'
  } >&2
  exit 1
}

command=${1:-}; shift || true
case $command in
  pre-commit)
    setup_staged hook
    if in_merge; then exit 0; fi
    p1_size; p8_moves; h_patterns ;;
  commit-msg)
    setup_staged hook
    message=$(clean_message <"$1"); header=${message%%$'\n'*}
    p3_message "$header" "$message"
    in_merge || q7_fix_test "$header" "$message" ;;
  staged)
    setup_staged preview
    [[ ${1:-} == -m ]] || { echo "usage: commit-checks.sh staged -m <message>" >&2; exit 2; }
    message=$(printf '%s\n' "$2" | clean_message); header=${message%%$'\n'*}
    p1_size; p8_moves; h_patterns; p3_message "$header" "$message"; q7_fix_test "$header" "$message" ;;
  commit)
    setup_commit "$1"
    message=$(git log -1 --format=%B "$TARGET"); header=${message%%$'\n'*}
    if [[ $(git rev-list --parents -n1 "$TARGET" | wc -w) -gt 2 ]]; then
      record ALL skip merge; exit 0
    fi
    p1_size; p8_moves; h_patterns; p3_message "$header" "$message"; q7_fix_test "$header" "$message" ;;
  *)
    sed -n '2,21p' "${BASH_SOURCE[0]}" >&2; exit 2 ;;
esac
finish
