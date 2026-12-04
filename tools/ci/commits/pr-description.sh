#!/usr/bin/env bash
# Fails when the description of a pull request mentions the agent that wrote it: a "Generated with" line, a session
# link or a co-signature (agent-mentions.sh). Reads the description from the standard input.
#
#   gh pr view 53 --json body -q .body | bash tools/ci/commits/pr-description.sh
set -euo pipefail

COMMITS_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")" && pwd)
readonly COMMITS_DIR
# shellcheck source=agent-mentions.sh
source "$COMMITS_DIR/agent-mentions.sh"

main() {
  local description
  local mention

  description=$(cat)
  mention=$(agent_mention "$description")

  if [[ -n $mention ]]; then
    printf 'The description mentions the agent that wrote the change: "%s".\n' "$mention" >&2
    printf 'Remove the line: nothing published names the tool that wrote it (AGENTS.md).\n' >&2
    exit 1
  fi

  echo 'The description mentions no agent.'
}

main "$@"
