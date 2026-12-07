#!/usr/bin/env bats
# Tests of the task db:upgrade, tools/tasks/db/upgrade, on its decisions before it moves anything: a fake docker answers
# what the volumes hold and logs every other call, so that a test sees whether the stack was touched. No container.
# The rehearsal of a real upgrade, with its failures, is in docs/runbooks/upgrade-postgresql.md.
#
#   bats tools/tasks/_test        (mise tools:test runs it)
# shellcheck disable=SC2154 # bats sets BATS_TEST_DIRNAME, BATS_TEST_TMPDIR, output and status.

bats_require_minimum_version 1.5.0

setup() {
  local source_root

  source_root=$(cd -- "$BATS_TEST_DIRNAME/../../.." && pwd)
  export REPO="$BATS_TEST_TMPDIR/repo"
  export BIN="$BATS_TEST_TMPDIR/bin"
  export LOG="$BATS_TEST_TMPDIR/log"
  export PATH="$BIN:$PATH"

  mkdir -p "$REPO/tools/tasks/db" "$BIN"
  cp -R "$source_root/tools/tasks/_lib" "$REPO/tools/tasks/_lib"
  cp "$source_root/tools/tasks/db/upgrade" "$REPO/tools/tasks/db/"
  printf 'services:\n  postgres:\n    image: postgres:18.7\n' > "$REPO/docker-compose.yml"
  touch "$LOG"
  fake_docker
}

# docker: the volumes of VOLUMES exist, the old one holds a 16 cluster whose checkpoint is CHECKPOINT, the new one holds
# STORED_MARK when set and carries LABEL. Any other call is logged.
fake_docker() {
  {
    echo '#!/bin/sh'
    cat << 'EOF'
case "$1 $2" in
  "volume inspect")
    if [ "$3" = -f ]; then echo "$LABEL"; else case " $VOLUMES " in *" $3 "*) ;; *) exit 1 ;; esac; fi
    exit 0
    ;;
  *) ;;
esac
case " $* " in
  *" cat /volume/PG_VERSION "*) echo 16 ;;
  *" cat /volume/upgraded-from-16 "*) [ -n "$STORED_MARK" ] && echo "$STORED_MARK" ;;
  *pg_controldata*) echo "$CHECKPOINT" ;;
  *) echo "$*" >> "$LOG" ;;
esac
EOF
  } > "$BIN/docker"

  chmod +x "$BIN/docker"
}

upgrade() {
  timeout 20 bash "$REPO/tools/tasks/db/upgrade"
}

@test "db:upgrade does nothing on a stack without a PostgreSQL 16 volume" {
  VOLUMES='' run -0 upgrade

  [[ $output == *'Nothing to upgrade'* ]]
  [[ ! -s $LOG ]]
}

@test "db:upgrade does nothing once the 18 volume holds the 16 cluster as it was left" {
  export VOLUMES='novelrealm_postgres_data novelrealm_postgres18_data'

  STORED_MARK='shut down 0/1' CHECKPOINT='shut down 0/1' run -0 upgrade

  [[ $output == *'Nothing to upgrade'* ]]
  [[ ! -s $LOG ]]
}

@test "db:upgrade stops before touching the stack when a server ran on the 16 volume after the upgrade" {
  export VOLUMES='novelrealm_postgres_data novelrealm_postgres18_data'

  STORED_MARK='shut down 0/1' CHECKPOINT='in production 0/2' run -1 upgrade

  [[ $output == *'upgrade-postgresql.md#after-a-rollback'* ]]
  [[ ! -s $LOG ]]
}

@test "db:upgrade refuses an 18 volume that the stack created, which may hold data, and stops nothing" {
  VOLUMES='novelrealm_postgres_data novelrealm_postgres18_data' LABEL='' run -1 upgrade

  [[ $output == *'was created by the stack on the new version'* ]]
  run -0 cat "$LOG"
  [[ $output != *stop* && $output != *'volume rm'* ]]
}
