#!/usr/bin/env bash
# mise dev:hooks: point git at the versioned commit hooks, once per clone (every worktree included).
# To turn them off: git config --unset core.hooksPath
set -euo pipefail

readonly HOOKS_PATH=tools/ci/commits/git-hooks
readonly DONE_MESSAGE="core.hooksPath = $HOOKS_PATH: every commit of this clone now runs the per-commit checks, and \
a ref update made by an agent is refused."

git config core.hooksPath "$HOOKS_PATH"
printf '%s\n' "$DONE_MESSAGE"
