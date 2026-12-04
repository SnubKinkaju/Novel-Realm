# What the tasks of tools/tasks share. Sourced by them, never run: mise lists only the executable files as tasks.
# shellcheck shell=bash

root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../../.." && pwd)
backup_dir="${BACKUP_DIR:-$root/db/backups}"

# The Compose project is named, so that its containers and volumes do not take the name of the clone's folder.
compose() {
  docker compose -p novelrealm --project-directory "$root" -f "$root/docker-compose.yml" "$@"
}

compose_dev() {
  docker compose -p novelrealm --project-directory "$root" -f "$root/docker-compose.yml" -f "$root/docker-compose.dev.yml" "$@"
}

fail() {
  echo "$*" >&2
  exit 1
}

# Asks for a word to be typed back before a step that destroys data.
confirm_word() {
  local word=$1 answer
  printf '   Type "%s" to go on: ' "$word"
  read -r answer || true
  [ "$answer" = "$word" ] || fail "Cancelled."
}
