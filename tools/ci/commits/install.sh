#!/usr/bin/env bash
# mise dev:hooks: point git at the versioned commit hooks, once per clone (every worktree included).
# To turn them off: git config --unset core.hooksPath
set -euo pipefail
git config core.hooksPath tools/ci/commits/git-hooks
printf 'core.hooksPath = tools/ci/commits/git-hooks: every commit of this clone now runs the per-commit checks, and a ref update made by an agent is refused.\n'

