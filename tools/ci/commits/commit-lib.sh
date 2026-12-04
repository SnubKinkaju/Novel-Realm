# Sourced by reviewed commit scripts such as commit.sh:
#
#   source tools/ci/commits/commit-lib.sh
#   gates_begin "$@"            # accepts --preview
#   git add -- <paths>          # stage the first commit (git add, hash-object + update-index...)
#   gates_commit "feat(api): ..."
#   git add -- <paths>
#   gates_commit "docs: ..."
#   gates_end
#
# --preview stages into a temporary index and records each planned commit as a
# commit object that no branch points to, then runs the per-commit checks on it:
# no ref, index or working-tree change. Without --preview, gates_commit runs
# `git commit`, and the commit hooks run the same checks.
gates_begin() {
  GATES_PREVIEW=0 GATES_STEP=0 GATES_FAILED=0
  GATES_CHECKS="$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)/commit-checks.sh"
  [[ ${1:-} == --preview ]] && GATES_PREVIEW=1
  if ! git diff --cached --quiet; then
    printf '%s\n' 'The index must be empty before running this script.' >&2
    exit 1
  fi
  if ((GATES_PREVIEW)); then
    GATES_TMP=$(mktemp -d)
    trap 'rm -rf -- "$GATES_TMP"' EXIT
    export GIT_INDEX_FILE="$GATES_TMP/index"
    git read-tree HEAD
    GATES_PARENT=$(git rev-parse HEAD)
  fi
}

gates_commit() {
  local message=$1 tree commit
  GATES_STEP=$((GATES_STEP + 1))
  if ((GATES_PREVIEW)); then
    tree=$(git write-tree)
    commit=$(printf '%s\n' "$message" | git commit-tree "$tree" -p "$GATES_PARENT")
    printf '\n== Commit %d: %s\n' "$GATES_STEP" "$message"
    git diff --stat "$GATES_PARENT" "$commit" | tail -n 1
    "$GATES_CHECKS" commit "$commit" && printf 'Per-commit checks pass.\n' || GATES_FAILED=1
    GATES_PARENT=$commit
    return 0
  fi
  if ! git commit -m "$message"; then
    printf '\nCommit %d refused: "%s". Earlier commits are made and its changes are still staged.\n' \
      "$GATES_STEP" "$message" >&2
    printf 'Fix the cause, then run the remaining steps by hand from this one.\n' >&2
    exit 1
  fi
}

gates_end() {
  ((GATES_PREVIEW)) || return 0
  if ((GATES_FAILED)); then
    printf '\nPreview: at least one planned commit fails the per-commit checks.\n' >&2
    exit 1
  fi
  printf '\nPreview only: every planned commit passes. No commit, index or working-tree change.\n'
}
