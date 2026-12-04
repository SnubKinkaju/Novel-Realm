# The functions of a reviewed commit script such as commit.sh, which sources this file:
#
#   source tools/ci/commits/commit-lib.sh
#   gates_begin "$@"            # accepts --preview
#   git add -- <paths>          # stage the first commit (git add, hash-object + update-index...)
#   gates_commit "feat(api): ..."
#   git add -- <paths>
#   gates_commit "docs: ..."
#   gates_end
#
# --preview stages into a temporary index and records each planned commit as a commit object that no branch points
# to, then runs the per-commit checks on it: no ref, index or working-tree change. Without --preview, gates_commit runs
# `git commit`, and the commit hooks run the same checks.
# shellcheck shell=bash

# The state of a run, shared by the three functions. The gates_ prefix keeps them apart from the caller's variables.
gates_preview=0
gates_step=0
gates_failed=0
gates_checks=''
gates_tmp=''
gates_parent=''

gates_begin() {
  local here

  gates_preview=0
  gates_step=0
  gates_failed=0
  here=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
  gates_checks="$here/commit-checks.sh"

  if [[ ${1:-} == --preview ]]; then
    gates_preview=1
  fi

  if ! git diff --cached --quiet; then
    printf '%s\n' 'The index must be empty before running this script.' >&2
    exit 1
  fi

  if ((gates_preview)); then
    gates_tmp=$(mktemp -d)
    trap 'rm -rf -- "$gates_tmp"' EXIT
    export GIT_INDEX_FILE="$gates_tmp/index"
    git read-tree HEAD
    gates_parent=$(git rev-parse HEAD)
  fi
}

# Records the planned commit as an unreferenced commit object and runs the per-commit checks on it.
gates_preview_commit() {
  local message=$1
  local tree commit

  tree=$(git write-tree)
  commit=$(printf '%s\n' "$message" | git commit-tree "$tree" -p "$gates_parent")
  printf '\n== Commit %d: %s\n' "$gates_step" "$message"
  git diff --shortstat "$gates_parent" "$commit"

  if "$gates_checks" commit "$commit"; then
    printf 'Per-commit checks pass.\n'
  else
    gates_failed=1
  fi

  gates_parent=$commit
}

gates_commit() {
  local message=$1

  gates_step=$((gates_step + 1))

  if ((gates_preview)); then
    gates_preview_commit "$message"
    return 0
  fi

  if ! git commit -m "$message"; then
    printf '\nCommit %d refused: "%s". Earlier commits are made and its changes are still staged.\n' \
      "$gates_step" "$message" >&2
    printf 'Fix the cause, then run the remaining steps by hand from this one.\n' >&2
    exit 1
  fi
}

gates_end() {
  ((gates_preview)) || return 0

  if ((gates_failed)); then
    printf '\nPreview: at least one planned commit fails the per-commit checks.\n' >&2
    exit 1
  fi

  printf '\nPreview only: every planned commit passes. No commit, index or working-tree change.\n'
}
