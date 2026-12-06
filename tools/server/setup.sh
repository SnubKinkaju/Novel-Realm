#!/usr/bin/env bash
# Sets a server up to run Novel Realm, or brings its setup up to date: run it from the clone that becomes the
# deployment, as often as needed. `mise server:install <host>` clones the repository and runs it over SSH from the
# owner's machine (docs/runbooks/set-up-the-deployment.md).
set -euo pipefail

HOME_DIR=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../.." && pwd)
readonly HOME_DIR
readonly RUNNER_DIR=${RUNNER_DIR:-$HOME/actions-runner-novelrealm}
readonly REPOSITORY_URL=${REPOSITORY_URL:-https://github.com/SnubKinkaju/Novel-Realm}
# The runner of GitHub Actions and the SHA-256 its release notes publish for linux-x64.
readonly RUNNER_VERSION=2.338.2
readonly RUNNER_SHA256=baebf204307bac6193480852732f0aba2ae97b6c5597c244f4d5558390147c40
readonly CRON_MARK='# novelrealm-backup'

# The temporary folder of the runner download, global so that the EXIT trap still sees it once main has returned.
work_dir=''

usage() {
  cat << 'EOF'
Usage: bash tools/server/setup.sh [--env-from <file>]

1. Checks that Docker, Docker Compose, git, curl and crontab are there, and that the user is in the docker group.
2. Writes the .env of the stack: a copy of --env-from (the .env of a former server or clone), else .env.example
   with a random JWT_SECRET and DB_PASSWORD, and the ports of a server it suggests: the site on port 80, the API and
   the database reachable from the server alone. The keys of .env.example it lacks are added.
3. Registers the self-hosted runner of the Release workflow with RUNNER_TOKEN and installs it as a service, unless
   it is registered already.
4. Schedules the daily backup, tools/server/backup.sh, at 03:17 in the crontab of the user.
EOF
}

fail() {
  echo "$*" >&2
  exit 1
}

check_tools() {
  local tool groups

  for tool in docker git curl crontab sha256sum openssl; do
    command -v "$tool" > /dev/null || fail "$tool is missing: install it, then run this script again."
  done

  docker compose version > /dev/null 2>&1 || fail "Docker Compose v2 is missing: install the docker-compose-plugin."
  groups=$(id -nG)
  [[ " $groups " == *' docker '* ]] \
    || fail "$USER is not in the docker group: sudo usermod -aG docker $USER, then log in again."
}

# The keys of .env.example, set in it rather than commented, that the .env lacks: added with their example value.
add_missing_keys() {
  local env=$1
  local listing line key
  local lines=()

  listing=$(grep -E '^[A-Z_]+=' "$HOME_DIR/.env.example") || fail "No key in $HOME_DIR/.env.example."
  mapfile -t lines <<< "$listing"
  for line in "${lines[@]}"; do
    key=${line%%=*}
    if ! grep -q "^$key=" "$env"; then
      echo "$line" >> "$env"
      echo ".env: added $key"
    fi
  done
}

write_env() {
  local from=$1
  local env=$HOME_DIR/.env
  local jwt database

  if [[ -f $env ]]; then
    echo ".env: kept"
  elif [[ -n $from ]]; then
    cp -- "$from" "$env" || fail "Cannot copy $from."
    echo ".env: copied from $from"
  else
    jwt=$(openssl rand -hex 32)
    database=$(openssl rand -hex 16)
    sed -e "s/^JWT_SECRET=.*/JWT_SECRET=$jwt/" -e "s/^DB_PASSWORD=.*/DB_PASSWORD=$database/" \
      -e 's/^# \(WEB_PUBLISH\|API_PUBLISH\|DB_PUBLISH\)=/\1=/' \
      "$HOME_DIR/.env.example" > "$env"
    echo ".env: written from .env.example; set CLOUDFLARE_TUNNEL_TOKEN, FRONTEND_URL and the mail in $env"
  fi

  chmod 600 "$env"
  add_missing_keys "$env"
}

register_runner() {
  local name

  work_dir=$(mktemp -d)
  trap 'rm -rf -- "$work_dir"' EXIT
  curl --silent --fail --location --output "$work_dir/runner.tar.gz" \
    "https://github.com/actions/runner/releases/download/v$RUNNER_VERSION/actions-runner-linux-x64-$RUNNER_VERSION.tar.gz" \
    || fail "The download of the runner failed: nothing installed."
  sha256sum --check --status <<< "$RUNNER_SHA256  $work_dir/runner.tar.gz" \
    || fail "The runner download does not match its checksum: nothing installed."

  mkdir -p "$RUNNER_DIR"
  tar -xzf "$work_dir/runner.tar.gz" -C "$RUNNER_DIR"
  name=$(hostname)
  (cd "$RUNNER_DIR" && ./config.sh --unattended --url "$REPOSITORY_URL" --token "$RUNNER_TOKEN" \
    --name "novelrealm-$name" --labels novelrealm --replace) || fail "The runner did not register: fetch a new token."
}

# The runner, registered once and run as a service. Its .env tells the Release workflow where the deployment lies: a
# service reads it when it starts, so a line added to a running runner restarts it.
install_runner() {
  local registered=true

  if [[ ! -f $RUNNER_DIR/.runner ]]; then
    [[ -n ${RUNNER_TOKEN:-} ]] \
      || fail "No RUNNER_TOKEN to register the runner with: mise server:install <host> fetches one."
    register_runner
    registered=false
  fi

  if ! grep -qs '^NOVELREALM_HOME=' "$RUNNER_DIR/.env"; then
    echo "NOVELREALM_HOME=$HOME_DIR" >> "$RUNNER_DIR/.env"
    if [[ $registered == true ]]; then
      (cd "$RUNNER_DIR" && sudo ./svc.sh stop && sudo ./svc.sh start) > /dev/null \
        || fail "The runner did not restart: cd $RUNNER_DIR && sudo ./svc.sh start."
    fi
  fi

  if [[ $registered == true ]]; then
    echo "Runner: registered already, $RUNNER_DIR"
    return 0
  fi

  (cd "$RUNNER_DIR" && sudo ./svc.sh install "$USER" && sudo ./svc.sh start) > /dev/null \
    || fail "The runner is registered but its service did not start: cd $RUNNER_DIR && sudo ./svc.sh install."
  echo "Runner: registered and started, $RUNNER_DIR"
}

schedule_backup() {
  local job current kept

  mkdir -p "$HOME_DIR/db/backups"
  job=$(printf '17 3 * * * bash %q >> %q 2>&1 %s' "$HOME_DIR/tools/server/backup.sh" \
    "$HOME_DIR/db/backups/backup.log" "$CRON_MARK")
  current=$(crontab -l 2> /dev/null || true)
  kept=$(grep -vF -- "$CRON_MARK" <<< "$current" || true)

  {
    if [[ -n $kept ]]; then
      echo "$kept"
    fi

    echo "$job"
  } | crontab -

  echo "Backup: every day at 03:17, into $HOME_DIR/db/backups"
}

main() {
  local from=''

  case ${1:-} in
    -h | --help)
      usage
      return 0
      ;;
    --env-from)
      from=${2:-}
      [[ -f $from ]] || fail "--env-from: no such file: $from"
      ;;
    '') ;;
    *)
      usage >&2
      exit 2
      ;;
  esac

  check_tools
  write_env "$from"
  install_runner
  schedule_backup
  echo
  echo "Set up: $HOME_DIR. The next release deploys here; bash $HOME_DIR/tools/server/deploy.sh <tag> deploys one now."
}

main "$@"
