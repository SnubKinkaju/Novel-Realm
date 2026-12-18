#!/usr/bin/env bash
# Per-commit checks. Each rule, under the code the reports give it:
#
#   P1  a commit changes at most 400 lines under apps/mobile, and at most 400 under apps/web; files marked
#       linguist-generated do not count
#   P3  the message is one Conventional Commits line: trailers may follow, a body or a mention of the agent that
#       wrote the change may not (a Co-Authored-By, a session trailer, a session link: agent-mentions.sh), and its
#       subject names what the commit changes rather than numbering a part of a series, such as (2/7) or part 2
#   P8  move then change: a commit that moves a file changes nothing in it but its import paths
#   Q7  a fix commit adds or changes a test file, or carries a `Test-exempt: <reason>` trailer
#   H1  an eslint, oxlint or ast-grep suppression names its rule and gives a reason after `--`
#   H3  no @ts-ignore, no @ts-nocheck; @ts-expect-error only under __tests__/, with a description
#   H4  no `v8|c8|istanbul|node:coverage ignore`, no `prettier-ignore`, no `jscpd:ignore-start|end`
#
# H1, H3 and H4 read the lines a commit adds to script, style and markup files. Run without arguments, the script
# prints how it is called: by the git hooks, by commit-lib.sh for a preview, and by CI on one commit.
set -uo pipefail # errexit off: every check runs whatever the previous ones found, and the report lists them all

export LC_ALL=C
# Read-only: never refresh or lock the index as a side effect (git status, git diff).
export GIT_OPTIONAL_LOCKS=0

COMMITS_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
readonly COMMITS_DIR
# shellcheck source=agent-mentions.sh
source "$COMMITS_DIR/agent-mentions.sh"
readonly P1_LIMIT=${GATES_P1_LIMIT:-400}
readonly TYPES='build|chore|ci|docs|feat|fix|perf|refactor|revert|style|test'
readonly SCOPE='[a-z0-9][a-z0-9._/-]*'
readonly HEADER_RE="^($TYPES)(\\($SCOPE(, ?$SCOPE)*\\))?!?: [^ ]"
# A part counter in a subject: (2/7), [2/7], (2 of 7), part 2, or 2 of 7 at the end. A fraction outside brackets, such
# as 16/9, is not one.
readonly PART_COUNTER_RE='[([][0-9]+ ?(/|of) ?[0-9]+[])]|(^|[^a-z])part [0-9]+|[0-9]+ of [0-9]+$'
readonly IGNORED_HEADER_RE='^(Merge |Revert "|(fixup|squash|amend)! )'
# What may follow the header: trailers only. `BREAKING CHANGE` is the one Conventional Commits footer without a dash.
readonly TRAILER_RE='^([A-Za-z][A-Za-z-]*|BREAKING CHANGE): .'
# Test files: the JUnit sources of the app and the API, and the .test or .spec files of the web client.
readonly JVM_TEST_RE='src/(test|androidTest)/.+\.(kt|java)'
readonly WEB_TEST_RE='[^/]*\.(test|spec)\.[cm]?[jt]sx?'
readonly TEST_RE="(^|/)($JVM_TEST_RE|$WEB_TEST_RE)\$"
readonly CODE_RE='\.(kt|kts|java|[cm]?[jt]sx?|css|html)$'
# The tooling of the checks, which only the owner edits: H1, H3 and H4 leave it out.
readonly TOOLING_RE='^(tools/weaver|tools/ci/commits|tools/ci/linters/(markdown|jvm|web))/'
# The clients, each judged on its own.
readonly P1_SCOPES=('apps/mobile/' 'apps/web/')
readonly BODY_ADVICE="keep it to one line, or split the commit. Explain in the pull request, in a comment or in a \
guide, and keep trailers such as 'Test-exempt:' if you need one"
readonly AGENT_REFUSAL="commits are never co-signed and never name the tool that wrote them: remove the line"

# What is compared, set by setup_staged or setup_commit: the index or a commit against its base, and where
# .gitattributes is read.
mode=''
base=''
target=''
attribute_source=()
empty_tree=''

# The failed checks, as "<code><TAB><detail>", printed together by finish.
failures=()

# P1's view of the change: each path with its changed lines, the generated ones, and the lines counted per client.
changed_paths=()
changed_sizes=()
declare -A generated=()
declare -A client_lines=()
declare -A client_files=()
generated_lines=0
outside_lines=0

usage() {
  cat << 'EOF'
Usage:
  commit-checks.sh pre-commit              git hook: index vs HEAD (P1 P8 H)
  commit-checks.sh commit-msg <file>       git hook: message + index (P3 Q7)
  commit-checks.sh staged -m <message>     preview: every check on the index
  commit-checks.sh commit <rev>            CI, calibration: one existing commit

Environment: GATES_FORMAT=tsv prints one "check<TAB>status<TAB>detail" line per check; GATES_SKIP="P8 Q7" skips
checks; GATES_P1_LIMIT overrides the limit; GATES_ATTR=worktree reads .gitattributes from the working tree
(calibration).
EOF
}

# Prints one "check<TAB>status<TAB>detail" line when GATES_FORMAT=tsv asks for them.
record() {
  local code=$1
  local status=$2
  local detail=${3:-}

  if [[ ${GATES_FORMAT:-} == tsv ]]; then
    printf '%s\t%s\t%s\n' "$code" "$status" "$detail"
  fi
}

# Keeps a failed check for the report of finish, and records it. The TSV line may carry a shorter detail.
check_failed() {
  local code=$1
  local detail=$2
  local short_detail=${3:-$2}

  failures+=("$code"$'\t'"$detail")
  record "$code" fail "$short_detail"
}

skipped() {
  local code=$1

  [[ " ${GATES_SKIP:-} " == *" $code "* ]]
}

# git passes no argument telling a hook that the commit is an amend; the git process that runs the hook is our parent,
# so read its arguments (best effort).
amending() {
  local arguments

  arguments=$(ps -o args= -p "$PPID" 2> /dev/null) || return 1
  [[ " $arguments " == *" --amend "* ]]
}

setup_staged() {
  local caller=$1

  mode=staged
  base=$(git rev-parse -q --verify HEAD) || base=$empty_tree

  if [[ $caller == hook ]] && amending; then
    base=$(git rev-parse -q --verify HEAD^1) || base=$empty_tree
  fi

  attribute_source=(--cached)

  if [[ ${GATES_ATTR:-} == worktree ]]; then
    attribute_source=()
  fi
}

setup_commit() {
  local revision=$1

  mode=commit
  target=$(git rev-parse --verify "$revision^{commit}") || exit 2
  base=$(git rev-parse -q --verify "$target^1") || base=$empty_tree
  attribute_source=(--source="$target")

  if [[ ${GATES_ATTR:-} == worktree ]]; then
    attribute_source=()
  fi
}

# The diff of the change being checked, with the options given.
change_diff() {
  local options=(--no-ext-diff --no-textconv --no-color --ignore-submodules "$@")

  if [[ $mode == staged ]]; then
    git -c core.quotePath=false diff --cached "${options[@]}" "$base"
  else
    git -c core.quotePath=false diff "${options[@]}" "$base" "$target"
  fi
}

in_merge() {
  local merge_head

  merge_head=$(git rev-parse --git-path MERGE_HEAD)
  [[ $mode == staged && -e $merge_head ]]
}

# Fills changed_paths and changed_sizes: each path the change touches, and its added plus deleted lines.
read_changed_sizes() {
  local record added deleted path

  # shellcheck disable=SC2312 # the paths are NUL-separated, which no variable can hold; a failed diff counts no line
  while IFS= read -r -d '' record; do
    IFS=$'\t' read -r added deleted path <<< "$record"

    # A rename leaves the path empty: its old and new paths follow as two more fields.
    if [[ -z $path ]]; then
      IFS= read -r -d '' _
      IFS= read -r -d '' path
    fi

    # A binary file counts no line.
    [[ $added == - ]] && added=0
    [[ $deleted == - ]] && deleted=0

    changed_paths+=("$path")
    changed_sizes+=($((added + deleted)))
  done < <(change_diff --numstat -z -M)
}

# Fills generated with the changed paths .gitattributes marks linguist-generated.
mark_generated_paths() {
  local path value

  ((${#changed_paths[@]})) || return 0

  # shellcheck disable=SC2312 # NUL-separated, as above; a path git check-attr does not answer for is counted
  while IFS= read -r -d '' path && IFS= read -r -d '' _ && IFS= read -r -d '' value; do
    if [[ $value == set || $value == true ]]; then
      generated[$path]=1
    fi
  done < <(printf '%s\0' "${changed_paths[@]}" | git check-attr "${attribute_source[@]}" --stdin -z linguist-generated)
}

# Adds each changed line to its client, to the generated files, or to the lines outside the clients.
count_client_lines() {
  local index path size scope

  for index in "${!changed_paths[@]}"; do
    path=${changed_paths[index]}
    size=${changed_sizes[index]}

    if [[ -n ${generated[$path]:-} ]]; then
      generated_lines=$((generated_lines + size))
      continue
    fi

    for scope in "${P1_SCOPES[@]}" ''; do
      [[ -z $scope || $path == "$scope"* ]] && break
    done

    if [[ -z $scope ]]; then
      outside_lines=$((outside_lines + size))
    else
      client_lines[$scope]=$((${client_lines[$scope]:-0} + size))
      client_files[$scope]+="$size $path"$'\n'
    fi
  done
}

# The three largest files of a client in the change, such as "a.kt (300), b.kt (120)".
largest_files() {
  local scope=$1

  printf '%s' "${client_files[$scope]}" \
    | sort -rn \
    | head -3 \
    | awk '{ printf "%s%s (%s)", (NR > 1 ? ", " : ""), $2, $1 }'
}

p1_size() {
  local detail='' over='' scope part

  skipped P1 && return

  read_changed_sizes
  mark_generated_paths
  count_client_lines

  for scope in "${P1_SCOPES[@]}"; do
    part="${client_lines[$scope]:-0} changed lines under $scope"

    if ((${client_lines[$scope]:-0} > P1_LIMIT)); then
      part+=" (largest: $(largest_files "$scope"))"
      over=1
    fi

    detail+="${detail:+, }$part"
  done

  detail+=", limit $P1_LIMIT for each ($generated_lines generated and $outside_lines outside the clients not counted)"

  if [[ -n $over ]]; then
    check_failed P1 "$detail"
  else
    record P1 pass "$detail"
  fi
}

# A moved file may differ from its source only in its import statements' module specifiers. JS/TS: each import or
# export-from statement is joined onto one line, its specifier blanked and its spacing normalized, and the statements
# are compared as a sorted list, so re-wrapping or re-ordering after a path change is accepted
# (normalize-js-imports.awk). Kotlin/Java: the package declaration is blanked and the import lines dropped, since a move
# to another package adds and removes imports as well as changing them.
normalize_imports() {
  local path=$1
  local calls='import|require|vi\.mock|vi\.importActual|vi\.importMock'

  case $path in
    *.kt | *.kts | *.java)
      sed -E \
        -e 's/^([[:space:]]*package[[:space:]]+)[A-Za-z0-9_.]+/\1_/' \
        -e '/^[[:space:]]*import[[:space:]]/d'
      ;;

    *.ts | *.tsx | *.js | *.jsx | *.mjs | *.cjs | *.mts | *.cts)
      awk -f "$COMMITS_DIR/normalize-js-imports.awk" \
        | sed -E "s/(($calls)\([[:space:]]*)(['\"])[^'\"]*(['\"])/\1''/g" \
        | sort
      ;;

    *.css)
      sed -E "s/^([[:space:]]*@import[[:space:]]+)(['\"])[^'\"]*(['\"])/\1''/"
      ;;

    *) cat ;;
  esac
}

# Whether two blobs differ only in what normalize_imports blanks for the language of the path.
same_but_imports() {
  local old_blob=$1
  local new_blob=$2
  local path=$3

  # shellcheck disable=SC2312 # the two outputs are compared: a failure on either side shows as a difference
  cmp -s \
    <(git cat-file blob "$old_blob" | normalize_imports "$path") \
    <(git cat-file blob "$new_blob" | normalize_imports "$path")
}

p8_moves() {
  local meta old new old_blob new_blob moved=0
  local changed=()

  skipped P8 && return

  # shellcheck disable=SC2312 # NUL-separated, as above; a failed diff finds no move
  while IFS= read -r -d '' meta; do
    IFS= read -r -d '' old
    IFS= read -r -d '' new
    read -r _ _ old_blob new_blob _ <<< "$meta"
    moved=$((moved + 1))

    [[ $old_blob == "$new_blob" ]] && continue

    if ! same_but_imports "$old_blob" "$new_blob" "$new"; then
      changed+=("$old -> $new")
    fi
  done < <(change_diff --raw -z -M --no-abbrev --diff-filter=R)

  if ((${#changed[@]})); then
    check_failed P8 "${#changed[@]} of $moved moved files also changed beyond import paths: ${changed[*]:0:3}"
  else
    record P8 pass "$moved moved files"
  fi
}

# The H1, H3 and H4 findings on the lines the change adds, one "<code><TAB><path>:<line> <what>" per line.
suppression_findings() {
  change_diff -U0 -M --diff-filter=AMR --src-prefix=a/ --dst-prefix=b/ \
    | GATES_CODE_RE=$CODE_RE GATES_TOOLING_RE=$TOOLING_RE awk -f "$COMMITS_DIR/added-line-suppressions.awk"
}

h_patterns() {
  local findings code lines count first

  skipped H && return

  if ! findings=$(suppression_findings); then
    check_failed H "the added-line scan failed" "scan failed"
    return
  fi

  for code in H1 H3 H4; do
    lines=$(awk -F'\t' -v rule="$code" '$1 == rule { print $2 }' <<< "$findings")

    if [[ -z $lines ]]; then
      record "$code" pass
      continue
    fi

    count=$(wc -l <<< "$lines")
    first=$(head -3 <<< "$lines" | paste -sd';' -)
    check_failed "$code" "$count added line(s): $first"
  done
}

# The message as git stores it: comments dropped, and everything below the scissors line.
clean_message() {
  sed '/^# -\{24\} >8 -\{24\}$/,$d' | git stripspace --strip-comments
}

# The first line of the message, after its header, that is neither blank nor a trailer.
message_body() {
  local message=$1

  printf '%s\n' "$message" \
    | tail -n +2 \
    | grep -v '^[[:space:]]*$' \
    | grep -Ev "$TRAILER_RE" \
    | head -1
}

# Why the message breaks P3, or nothing.
p3_problem() {
  local header=$1
  local message=$2
  local body
  local mention

  if ! [[ $header =~ $HEADER_RE ]]; then
    printf '%s\n' "header is not '<type>(<scope>)!: <subject>' with type in $TYPES"
  elif ((${#header} > 100)); then
    printf '%s\n' "header is ${#header} characters, limit 100"
  elif [[ ${header#*: } =~ ^[A-Z][a-z] ]]; then
    printf '%s\n' "subject starts with a capitalized word"
  elif [[ $header == *. ]]; then
    printf '%s\n' "subject ends with a period"
  # A large change split into commits reads as a list of what each one does: a counter tells the reader nothing.
  elif [[ ${header#*: } =~ $PART_COUNTER_RE ]]; then
    printf '%s\n' "subject numbers a part of a series (\"${BASH_REMATCH[0]}\"): name what this commit changes instead"
  else
    # One line, and the trailers. A commit that needs a story is either too large, or the story belongs where it is
    # read: the pull request, a comment beside the code, or a guide. A commit body is read by nobody.
    body=$(message_body "$message")

    if [[ -n $body ]]; then
      printf '%s\n' "the message has a body (\"$body\"): $BODY_ADVICE"
    # The history names the person who committed. A tool that co-signs the work, or links to its session, claims a
    # share of it.
    else
      mention=$(agent_mention "$message")

      if [[ -n $mention ]]; then
        printf '%s\n' "the message mentions the agent that wrote it (\"$mention\"): $AGENT_REFUSAL"
      fi
    fi
  fi
}

p3_message() {
  local header=$1
  local message=$2
  local detail

  skipped P3 && return

  if [[ $header =~ $IGNORED_HEADER_RE ]]; then
    record P3 pass "ignored: $header"
    return
  fi

  detail=$(p3_problem "$header" "$message")

  if [[ -n $detail ]]; then
    check_failed P3 "$detail: $header"
  else
    record P3 pass
  fi
}

# The first three test files the change adds or changes, separated by spaces.
changed_tests() {
  change_diff --name-only -z -M --diff-filter=AMR \
    | tr '\0' '\n' \
    | grep -E "$TEST_RE" \
    | head -3 \
    | paste -sd' ' -
}

# The reason of the message's `Test-exempt:` trailer, or nothing.
test_exemption() {
  local message=$1

  printf '%s\n' "$message" \
    | git interpret-trailers --parse \
    | sed -n 's/^Test-exempt: *//p' \
    | head -1
}

q7_fix_test() {
  local header=$1
  local message=$2
  local tests exempt

  skipped Q7 && return

  if ! [[ $header =~ ^fix(\(|!|:) ]]; then
    record Q7 pass "not a fix"
    return
  fi

  tests=$(changed_tests)

  if [[ -n $tests ]]; then
    record Q7 pass "$tests"
    return
  fi

  # A fix that no test can express (a visual alignment, a build setting) declares it.
  exempt=$(test_exemption "$message")

  if ((${#exempt} >= 10)); then
    record Q7 pass "exempt: $exempt"
    return
  fi

  check_failed Q7 "a fix commit adds or changes no test file (or declare 'Test-exempt: <reason>' as a trailer)" \
    "no test file"
}

every_check() {
  local header=$1
  local message=$2

  p1_size
  p8_moves
  h_patterns
  p3_message "$header" "$message"
  q7_fix_test "$header" "$message"
}

# The pre-commit hook. Concluding a merge skips the diff checks: the merged commits are checked on their own.
run_pre_commit() {
  setup_staged hook

  if in_merge; then
    exit 0
  fi

  p1_size
  p8_moves
  h_patterns
}

run_commit_msg() {
  local message_file=$1
  local message header

  setup_staged hook
  message=$(clean_message < "$message_file")
  header=${message%%$'\n'*}

  p3_message "$header" "$message"
  in_merge || q7_fix_test "$header" "$message"
}

run_staged() {
  local flag=${1:-}
  local message header

  setup_staged preview

  if [[ $flag != -m ]]; then
    echo "usage: commit-checks.sh staged -m <message>" >&2
    exit 2
  fi

  message=$(printf '%s\n' "$2" | clean_message)
  header=${message%%$'\n'*}
  every_check "$header" "$message"
}

run_commit() {
  local revision=$1
  local message header parents

  setup_commit "$revision"
  message=$(git log -1 --format=%B "$target")
  header=${message%%$'\n'*}
  parents=$(git rev-list --parents -n1 "$target" | wc -w)

  # A merge commit: the commits it merges are checked on their own.
  if ((parents > 2)); then
    record ALL skip merge
    exit 0
  fi

  every_check "$header" "$message"
}

# Exits 0 when every check passed; otherwise prints the failures to stderr, unless GATES_FORMAT=tsv, and exits 1.
finish() {
  local failure

  ((${#failures[@]})) || exit 0
  [[ ${GATES_FORMAT:-} == tsv ]] && exit 1

  {
    printf 'Commit checks failed:\n'

    for failure in "${failures[@]}"; do
      printf '  %-3s %s\n' "${failure%%$'\t'*}" "${failure#*$'\t'}"
    done

    printf 'Rules: the header of tools/ci/commits/commit-checks.sh. Only the user may bypass them, with --no-verify.\n'
  } >&2

  exit 1
}

main() {
  local command=${1:-}

  shift || true
  empty_tree=$(git hash-object -t tree /dev/null)

  case $command in
    pre-commit) run_pre_commit ;;
    commit-msg) run_commit_msg "$@" ;;
    staged) run_staged "$@" ;;
    commit) run_commit "$@" ;;
    *)
      usage >&2
      exit 2
      ;;
  esac

  finish
}

main "$@"
