#!/usr/bin/env bats
# Tests of the scripts of a server, tools/server/deploy.sh and tools/server/setup.sh, in a fake deployment: a folder
# with the scripts and fake tasks, and fake docker, git, curl, crontab, id and sudo first on the PATH. Each fake
# writes what it is asked to a log, so that a test reads the steps in their order. No network, no container.
#
#   bats tools/tasks/_test        (mise tools:test runs it)
# shellcheck disable=SC2154 # bats sets BATS_TEST_DIRNAME, BATS_TEST_TMPDIR, output and status.

bats_require_minimum_version 1.5.0

setup() {
  export DEPLOYMENT="$BATS_TEST_TMPDIR/novel realm"
  export BIN="$BATS_TEST_TMPDIR/bin"
  export LOG="$BATS_TEST_TMPDIR/log"
  export NOVELREALM_HOME=$DEPLOYMENT
  export RUNNER_DIR="$BATS_TEST_TMPDIR/runner"
  export PATH="$BIN:$PATH"

  fake_deployment
  fake_docker
  fake_git_and_curl
}

# The scripts of the server in a clone with a short .env.example, and tasks that log their name.
fake_deployment() {
  local source_root

  source_root=$(cd -- "$BATS_TEST_DIRNAME/../../.." && pwd)
  mkdir -p "$DEPLOYMENT/tools/server" "$DEPLOYMENT/tools/tasks/db" "$BIN"
  cp "$source_root"/tools/server/*.sh "$DEPLOYMENT/tools/server/"
  printf 'JWT_SECRET=\nDB_PASSWORD=\n# WEB_PUBLISH=80\n# API_PUBLISH=127.0.0.1:8080\n# DB_PUBLISH=127.0.0.1:5433\n' \
    > "$DEPLOYMENT/.env.example"
  touch "$LOG"

  fake_program "$DEPLOYMENT/tools/tasks/db/backup" << 'EOF'
echo "backup" >> "$LOG"
EOF
  fake_program "$DEPLOYMENT/tools/tasks/db/migrate" << 'EOF'
echo "migrate" >> "$LOG"
EOF
  fake_program "$DEPLOYMENT/tools/tasks/db/upgrade" << 'EOF'
echo "upgrade" >> "$LOG"
[ -z "$UPGRADE_FAILS" ]
EOF
}

# docker: a running database; `up`, `run` and `pull` logged with the version of the release, `run` failing when
# HAND_OVER_FAILS is set; the site on port 80.
fake_docker() {
  fake_program "$BIN/docker" << 'EOF'
case $1 in
  ps) echo 0123456789ab ;;
  pull) echo "pull $3" >> "$LOG"; [ "$3" != "$MISSING_IMAGE" ] ;;
  image)
    case "$5" in
      *:1.6.2) echo 1.6.0 ;;
      *) ;;
    esac
    ;;
  compose)
    echo "$NOVELREALM_VERSION $NOVELREALM_APP_VERSION" >> "$LOG.versions"
    case " $* " in
      *" version "*) ;;
      *" port web 80 "*) echo '0.0.0.0:80' ;;
      *" up "*) for last; do :; done; echo "up $NOVELREALM_VERSION $last" >> "$LOG" ;;
      *" run "*) for last; do :; done; echo "run $NOVELREALM_VERSION $last" >> "$LOG"; [ -z "$HAND_OVER_FAILS" ] ;;
      *) ;;
    esac
    ;;
  *) ;;
esac
EOF
}

# git logs the checkouts; curl finds the site, and the API answers 401 unless API_STATUS says otherwise.
fake_git_and_curl() {
  fake_program "$BIN/git" << 'EOF'
case $3 in
  checkout) echo "checkout $6" >> "$LOG" ;;
  *) ;;
esac
EOF
  fake_program "$BIN/curl" << 'EOF'
case " $* " in
  *"/api/users/me "*) printf '%s' "${API_STATUS:-401}" ;;
  *) ;;
esac
EOF
}

fake_program() {
  local path=$1

  {
    echo '#!/bin/sh'
    cat
  } > "$path"

  chmod +x "$path"
}

deploy() {
  timeout 20 bash "$DEPLOYMENT/tools/server/deploy.sh" "$@"
}

setup_server() {
  timeout 20 bash "$DEPLOYMENT/tools/server/setup.sh" "$@"
}

# The fakes setup.sh meets besides docker: the user in the docker group, a crontab kept in a file, and sudo.
fake_server_tools() {
  fake_program "$BIN/id" << 'EOF'
echo "zestones adm docker"
EOF
  fake_program "$BIN/crontab" << 'EOF'
if [ "$1" = "-l" ]; then cat "$LOG.cron" 2>/dev/null; else cat > "$LOG.cron"; fi
EOF
  fake_program "$BIN/sudo" << 'EOF'
echo "sudo $*" >> "$LOG"
EOF
}

@test "deploy.sh refuses a tag that is not a release, as wrong usage" {
  run -2 deploy 1.3.0

  [[ $output == *'Usage: bash tools/server/deploy.sh <tag>'* ]]
}

@test "deploy.sh refuses a deployment without .env, and says how to set the server up" {
  run -1 deploy v1.3.0

  [[ $output == *'mise server:install'* ]]
}

@test "deploy.sh backs up, pulls, checks out, upgrades, migrates, hands the uploads over, then starts the release" {
  touch "$DEPLOYMENT/.env"

  run -0 deploy v1.3.0

  run -0 cat "$LOG"
  [[ $output == "backup
pull ghcr.io/novel-realm/novel-realm-api:1.3.0
pull ghcr.io/novel-realm/novel-realm-web:1.3.0
checkout v1.3.0
upgrade
up 1.3.0 postgres
migrate
run 1.3.0 /app/uploads
up 1.3.0 --no-build" ]]
  [[ $(< "$DEPLOYMENT/.deployed") == v1.3.0 ]]
}

@test "deploy.sh starts the previous release again, and not the new API, when the uploads cannot be handed over" {
  touch "$DEPLOYMENT/.env"
  echo v1.2.0 > "$DEPLOYMENT/.deployed"

  HAND_OVER_FAILS=1 run -1 deploy v1.3.0

  [[ $output == *'Starting v1.2.0 again.'* ]]
  run -0 tail -n 4 "$LOG"
  [[ $output == "migrate
run 1.3.0 /app/uploads
checkout v1.2.0
up 1.2.0 --no-build" ]]
  [[ $(< "$DEPLOYMENT/.deployed") == v1.2.0 ]]
}

@test "deploy.sh starts the previous release again when the new one does not answer, and fails" {
  touch "$DEPLOYMENT/.env"
  echo v1.2.0 > "$DEPLOYMENT/.deployed"

  API_STATUS=502 PROBE_SECONDS=0 run -1 deploy v1.3.0

  [[ $output == *'Starting v1.2.0 again.'* ]]
  run -0 tail -n 2 "$LOG"
  [[ $output == "checkout v1.2.0
up 1.2.0 --no-build" ]]
  [[ $(< "$DEPLOYMENT/.deployed") == v1.2.0 ]]
}

@test "deploy.sh starts the previous release again, and not the new one, when the database cannot move" {
  touch "$DEPLOYMENT/.env"
  echo v1.2.0 > "$DEPLOYMENT/.deployed"

  UPGRADE_FAILS=1 run -1 deploy v1.3.0

  [[ $output == *'nothing was deployed, the former release runs'* ]]
  run -0 tail -n 4 "$LOG"
  [[ $output == "checkout v1.3.0
upgrade
checkout v1.2.0
up 1.2.0 --no-build" ]]
  [[ $(< "$DEPLOYMENT/.deployed") == v1.2.0 ]]
}

@test "deploy.sh leaves the clone where it is when an image of the release is missing" {
  touch "$DEPLOYMENT/.env"

  MISSING_IMAGE=ghcr.io/novel-realm/novel-realm-web:1.3.0 run -1 deploy v1.3.0

  [[ $output == *'No image ghcr.io/novel-realm/novel-realm-web:1.3.0'* ]]
  run -0 cat "$LOG"
  [[ $output != *checkout* ]]
}

@test "deploy.sh uses the published app version on deploy, manual redeploy and rollback" {
  touch "$DEPLOYMENT/.env"

  run -0 deploy v1.6.1 1.6.0
  run -0 tail -n 1 "$LOG.versions"
  [[ $output == '1.6.1 1.6.0' ]]

  run -0 deploy v1.6.2
  run -0 tail -n 1 "$LOG.versions"
  [[ $output == '1.6.2 1.6.0' ]]

  UPGRADE_FAILS=1 run -1 deploy v1.7.0 1.7.0
  run -0 tail -n 1 "$LOG.versions"
  [[ $output == '1.6.2 1.6.0' ]]

  run -0 deploy v1.3.0
  run -0 tail -n 1 "$LOG.versions"
  [[ $output == '1.3.0 1.3.0' ]]
}

@test "setup.sh writes a server .env with random secrets, then keeps it and adds the keys it lacks" {
  fake_server_tools
  mkdir -p "$RUNNER_DIR"
  touch "$RUNNER_DIR/.runner"

  run -0 setup_server

  run -0 cat "$DEPLOYMENT/.env"
  [[ $output =~ JWT_SECRET=[0-9a-f]{64} ]]
  [[ $output == *$'\nWEB_PUBLISH=80\nAPI_PUBLISH=127.0.0.1:8080\nDB_PUBLISH=127.0.0.1:5433'* ]]
  echo 'ADMIN_EMAILS=' >> "$DEPLOYMENT/.env.example"

  run -0 setup_server

  [[ $output == *'.env: kept'* && $output == *'.env: added ADMIN_EMAILS'* ]]
}

@test "setup.sh tells the registered runner where the deployment lies, once, and schedules one backup" {
  fake_server_tools
  mkdir -p "$RUNNER_DIR"
  touch "$RUNNER_DIR/.runner" "$DEPLOYMENT/.env"

  run -0 setup_server
  run -0 setup_server

  [[ $(< "$RUNNER_DIR/.env") == "NOVELREALM_HOME=$DEPLOYMENT" ]]
  run -0 grep -c 'sudo ./svc.sh start' "$LOG"
  [[ $output == 1 ]]
  run -0 grep -c 'novelrealm-backup' "$LOG.cron"
  [[ $output == 1 ]]
}

@test "setup.sh refuses to register a runner without a token, and says where one comes from" {
  fake_server_tools
  touch "$DEPLOYMENT/.env"

  run -1 setup_server

  [[ $output == *'mise server:install <host> fetches one'* ]]
}
