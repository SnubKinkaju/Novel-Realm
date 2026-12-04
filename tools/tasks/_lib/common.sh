# What the tasks of tools/tasks share. Sourced by them, never run: mise lists only the executable files as tasks.
# shellcheck shell=bash
# shellcheck disable=SC2034 # the constants are read by the tasks that source this file.

# The root of the repository, and the folder of the database backups.
ROOT=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../../.." && pwd)
readonly ROOT
readonly BACKUP_DIR=${BACKUP_DIR:-$ROOT/db/backups}

# The Compose project is named, so that its containers and volumes do not take the name of the clone's folder.
compose() {
  docker compose -p novelrealm --project-directory "$ROOT" -f "$ROOT/docker-compose.yml" "$@"
}

compose_dev() {
  compose -f "$ROOT/docker-compose.dev.yml" "$@"
}

fail() {
  echo "$*" >&2
  exit 1
}

# Asks for a word to be typed back before a step that destroys data.
confirm_word() {
  local word=$1
  local answer

  printf '   Type "%s" to go on: ' "$word"
  read -r answer || true

  [[ $answer == "$word" ]] || fail "Cancelled."
}

# Stops when the web client's dependencies are not installed: its tasks run the tools of apps/web/node_modules.
require_web_tool() {
  local tool=$1

  [[ -x "$ROOT/apps/web/node_modules/.bin/$tool" ]] \
    || fail "The web client's dependencies are not installed: npm install in apps/web."
}
