#!/usr/bin/env bash
# Pull request CI: runs the per-commit checks of commit-checks.sh over every commit of a range, and writes what they
# found to the job summary.
#
#   pr-commits.sh <base> <head>
#
# A commit that fails a check is listed as a warning and in the summary: the commit hook was bypassed or not installed.
# The job never fails on it; the review of the pull request decides. Bot commits (Dependabot, the Actions bot) are
# counted and skipped: their messages carry a body the P3 check refuses, and nobody of the project wrote them.
set -uo pipefail # every commit is checked whatever the previous ones gave; the failures are collected, not fatal

export LC_ALL=C
# Read-only: never refresh or lock the index as a side effect.
export GIT_OPTIONAL_LOCKS=0
# Every commit is judged by the rules of the checked-out result, .gitattributes included.
export GATES_ATTR=worktree

readonly BOT_AUTHORS='^(github-actions|dependabot)\[bot\]@users\.noreply\.github\.com$'
readonly DETAIL_LIMIT=600

COMMITS_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
readonly COMMITS_DIR
readonly SUMMARY=${GITHUB_STEP_SUMMARY:-/dev/stdout}

# What the run found, filled commit after commit and written by write_summary.
checked=0
skipped=0
noncompliant=0
rows=()
exemptions=()
declare -A failures_per_check=()

fail() {
  echo "$*" >&2
  exit 2
}

# Escapes the pipes of a Markdown table cell.
table_cell() {
  sed 's/|/\\|/g'
}

# Records the failed checks of one commit: a table row, a warning annotation, and the count of each check.
record_failures() {
  local sha=$1
  local failed=$2
  local subject checks details check

  noncompliant=$((noncompliant + 1))
  subject=$(git log -1 --format=%s "$sha" | table_cell)
  checks=$(cut -f1 <<< "$failed" | paste -sd' ' -)
  details=$(
    awk -F'\t' '{ printf "%s%s: %s", (NR > 1 ? "<br>" : ""), $1, $3 }' <<< "$failed" \
      | table_cell \
      | cut -c "1-$DETAIL_LIMIT"
  )

  for check in $checks; do
    failures_per_check[$check]=$((${failures_per_check[$check]:-0} + 1))
  done

  rows+=("| \`${sha:0:8}\` | $subject | $checks | $details |")
  echo "::warning title=Per-commit checks::${sha:0:8} $checks: $subject"
}

# Runs the checks on one commit and records what they found.
check_commit() {
  local sha=$1
  local report exempt failed subject

  report=$(GATES_FORMAT=tsv "$COMMITS_DIR/commit-checks.sh" commit "$sha")
  exempt=$(awk -F'\t' '$1 == "Q7" && $3 ~ /^exempt: / { sub(/^exempt: /, "", $3); print $3 }' <<< "$report")

  if [[ -n $exempt ]]; then
    subject=$(git log -1 --format=%s "$sha")
    exemptions+=("- \`${sha:0:8}\` $subject: $exempt")
  fi

  failed=$(awk -F'\t' '$2 == "fail"' <<< "$report")

  if [[ -n $failed ]]; then
    record_failures "$sha" "$failed"
  fi
}

# The counts per check, such as "P1: 2, P3: 1".
counts_per_check() {
  local check

  for check in "${!failures_per_check[@]}"; do
    printf '%s: %s\n' "$check" "${failures_per_check[$check]}"
  done | sort | paste -sd',' - | sed 's/,/, /g'
}

write_summary() {
  local rules='P1 size, P3 message, P8 move then change, Q7 fix with a test, H1/H3/H4 suppressions'
  local counts

  echo "## Per-commit checks"
  echo
  echo "$checked commits checked ($rules); $skipped bot commits skipped."

  if ((noncompliant == 0)); then
    echo "Every commit complies."
  else
    counts=$(counts_per_check)
    echo "$noncompliant commits do not comply ($counts): the commit hook was bypassed or not installed."
    echo "They do not fail this job."
    echo
    echo "<details><summary>The $noncompliant commits</summary>"
    echo
    echo "| Commit | Subject | Checks | Details |"
    echo "|---|---|---|---|"
    printf '%s\n' "${rows[@]}"
    echo
    echo "</details>"
  fi

  if ((${#exemptions[@]} > 0)); then
    echo
    echo "Fix commits without a test, with a declared exemption (Q7):"
    printf '%s\n' "${exemptions[@]}"
  fi
}

main() {
  local base=${1:-}
  local head=${2:-}
  local range commits sha author

  [[ -n $base && -n $head ]] || fail "usage: pr-commits.sh <base> <head>"
  range=$(git rev-list --no-merges --reverse "$base..$head") || fail "git cannot list $base..$head."
  mapfile -t commits <<< "$range"

  for sha in "${commits[@]}"; do
    [[ -n $sha ]] || continue
    author=$(git log -1 --format=%ae "$sha")

    if [[ $author =~ $BOT_AUTHORS ]]; then
      skipped=$((skipped + 1))
      continue
    fi

    checked=$((checked + 1))
    check_commit "$sha"
  done

  write_summary >> "$SUMMARY"
}

main "$@"
