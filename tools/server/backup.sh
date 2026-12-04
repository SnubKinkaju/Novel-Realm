#!/usr/bin/env bash
# The daily backup of the server, which tools/server/setup.sh schedules with cron: the database and the uploads into
# db/backups/ of the clone this script lies in, through the task db:backup, then the backups older than
# BACKUP_KEEP_DAYS days (14 by default) removed.
set -euo pipefail

HOME_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
readonly HOME_DIR
readonly KEEP_DAYS=${BACKUP_KEEP_DAYS:-14}

usage() {
  cat << 'EOF'
Usage: bash tools/server/backup.sh

Backs the database and the uploads up into db/backups/ of this clone, and removes the backups older than
BACKUP_KEEP_DAYS days (14 by default).
EOF
}

main() {
  local stamp

  case ${1:-} in
    -h | --help)
      usage
      return 0
      ;;
    '') ;;
    *)
      usage >&2
      exit 2
      ;;
  esac

  stamp=$(date --iso-8601=seconds)
  echo "== $stamp"
  bash "$HOME_DIR/tools/tasks/db/backup"
  find "$HOME_DIR/db/backups" -maxdepth 1 -type f \( -name 'novelrealm_*.dump' -o -name 'uploads_*.tar.gz' \) \
    -mtime "+$KEEP_DAYS" -print -delete
}

main "$@"
