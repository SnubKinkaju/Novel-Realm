#!/usr/bin/env bash
# Deploys a release on the server. The self-hosted runner of the Release workflow runs it from its checkout of the
# release; the owner runs it by hand to deploy again or to go back to an earlier release
# (docs/operations/deployment.md). The deployment is the clone NOVELREALM_HOME (~/novelrealm by default) that
# tools/server/setup.sh set up: its .env, its backups and the record of the deployed release stay there from one
# release to the next.
set -euo pipefail

readonly HOME_DIR=${NOVELREALM_HOME:-$HOME/novelrealm}
readonly IMAGES=${NOVELREALM_IMAGES:-ghcr.io/novel-realm/novel-realm}
readonly PROBE_SECONDS=${PROBE_SECONDS:-180}
readonly DEPLOYED=$HOME_DIR/.deployed

usage() {
  cat << 'EOF'
Usage: bash tools/server/deploy.sh <tag> [app-version], such as v1.3.0

1. Backs up the database and the uploads, when the stack runs.
2. Pulls the images of the release from GHCR, then moves the clone to the tag.
3. Moves the database to the PostgreSQL major of the release when it is still on the former one, into a new volume
   (docs/runbooks/upgrade-postgresql.md); else starts the previous release again and fails.
4. Runs the migrations of db/migrations, hands the uploads over to the user the API image runs as, then starts the
   stack on the new images.
5. Waits until the site and the API answer; else starts the previous release again and fails. The migrations are not
   undone: the backup of step 1 restores the data (docs/runbooks/restore-a-backup.md).
EOF
}

fail() {
  echo "$*" >&2
  exit 1
}

# docker compose on the stack of a release, with the tunnel when the .env holds its token.
release_compose() {
  local version=$1
  local profiles=()

  shift
  if grep -qs '^CLOUDFLARE_TUNNEL_TOKEN=.' "$HOME_DIR/.env"; then
    profiles=(--profile tunnel)
  fi

  NOVELREALM_VERSION=$version NOVELREALM_IMAGES=$IMAGES docker compose -p novelrealm \
    --project-directory "$HOME_DIR" -f "$HOME_DIR/docker-compose.yml" -f "$HOME_DIR/docker-compose.release.yml" \
    "${profiles[@]}" "$@"
}

back_up_if_running() {
  local running

  running=$(docker ps -q --filter label=com.docker.compose.project=novelrealm \
    --filter label=com.docker.compose.service=postgres)
  if [[ -z $running ]]; then
    echo "No database runs: nothing to back up."
    return 0
  fi

  bash "$HOME_DIR/tools/tasks/db/backup" || fail "The backup failed: nothing was deployed."
}

pull_images() {
  local version=$1

  local image

  for image in "$IMAGES-api:$version" "$IMAGES-web:$version"; do
    docker pull --quiet "$image" > /dev/null \
      || fail "No image $image on GHCR (or docker is not logged in to ghcr.io): nothing was deployed."
  done
}

# Manual redeploys and rollbacks use the app version recorded when this image was built.
# Before the label existed, every release carried its own APK.
image_app_version() {
  local version=$1
  local label

  label=$(docker image inspect --format '{{with index .Config.Labels "com.novelrealm.app-version"}}{{.}}{{end}}' \
    "$IMAGES-api:$version") || return 1
  echo "${label:-$version}"
}

# Moves the clone to the tag; returns 1 when it cannot.
check_out() {
  local tag=$1
  local changes

  git -C "$HOME_DIR" fetch --quiet --tags --force origin || return 1
  changes=$(git -C "$HOME_DIR" status --porcelain --untracked-files=no) || return 1
  if [[ -n $changes ]]; then
    echo "The clone $HOME_DIR has local changes, which a release would overwrite: git -C $HOME_DIR status." >&2
    return 1
  fi

  git -C "$HOME_DIR" checkout --quiet --detach "$tag"
}

# A new PostgreSQL major takes the data into a new volume while the former stack runs. When that fails, or the job is
# cancelled, which stops the upgrade too and lets it undo its steps first, the former release starts again: the clone
# then matches the stack that runs.
upgrade_database() {
  local previous=$1
  local status=0

  trap 'status=130' INT
  trap 'status=143' TERM
  bash "$HOME_DIR/tools/tasks/db/upgrade" || status=$?
  trap - INT TERM
  if ((status == 0)); then
    return 0
  fi

  roll_back "$previous"
  fail "The database did not move to the PostgreSQL of the release: nothing was deployed, the former release runs" \
    "(docs/runbooks/upgrade-postgresql.md)."
}

# The API image runs as the user novelrealm, who owns the uploads folder of the image, and a new volume takes that
# owner. A volume that an image running as root filled keeps root as the owner of its folders, where the API could not
# add a file: the image hands them over as root before the API starts, at every deployment, which changes nothing on a
# volume already handed over.
hand_over_uploads() {
  local version=$1

  release_compose "$version" run --rm --no-deps -T --user root --entrypoint chown api -R novelrealm:novelrealm \
    /app/uploads
}

# The database first, the migrations, the uploads, then the rest of the stack; returns 1 at the first step that fails.
start_release() {
  local version=$1

  release_compose "$version" up -d --no-build --wait postgres || return 1
  bash "$HOME_DIR/tools/tasks/db/migrate" || return 1
  hand_over_uploads "$version" || return 1
  release_compose "$version" up -d --no-build
}

# Answers yes once the site answers and relays the API: /api/users/me without a session is 401 from a running API, and
# 502 from nginx while the API starts.
answers() {
  local version=$1
  local published status

  published=$(release_compose "$version" port web 80) || return 1
  curl --silent --fail --output /dev/null "http://127.0.0.1:${published##*:}/" || return 1
  status=$(curl --silent --output /dev/null --write-out '%{http_code}' "http://127.0.0.1:${published##*:}/api/users/me")
  [[ $status == 401 ]]
}

wait_until_answers() {
  local version=$1
  local deadline=$((SECONDS + PROBE_SECONDS))

  until answers "$version"; do
    if ((SECONDS >= deadline)); then
      return 1
    fi

    sleep 5
  done
}

roll_back() {
  local previous=$1

  if [[ -z $previous ]]; then
    echo "No previous release recorded in $DEPLOYED: start the former stack by hand" \
      "(docs/runbooks/publish-a-release.md)." >&2
    return 0
  fi

  echo "Starting $previous again." >&2
  if ! NOVELREALM_APP_VERSION=$(image_app_version "${previous#v}") || ! check_out "$previous" \
    || ! release_compose "${previous#v}" up -d --no-build; then
    echo "$previous did not start either: docs/runbooks/restore-a-backup.md says how to restore by hand." >&2
  fi
}

main() {
  local tag=${1:-}
  local previous=''
  local app_version=${2:-}

  case $tag in
    -h | --help)
      usage
      return 0
      ;;
    *) ;;
  esac

  if [[ ! $tag =~ ^v[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
    usage >&2
    exit 2
  fi

  [[ -f $HOME_DIR/.env ]] \
    || fail "No $HOME_DIR/.env: set the server up first, with mise server:install" \
      "(docs/runbooks/set-up-the-deployment.md)."
  if [[ -f $DEPLOYED ]]; then
    previous=$(< "$DEPLOYED")
  fi

  back_up_if_running
  pull_images "${tag#v}"
  if [[ -z $app_version ]]; then
    app_version=$(image_app_version "${tag#v}") || fail "Could not read the app version from the API image."
  fi

  [[ $app_version =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail "Invalid app version: $app_version."
  export NOVELREALM_APP_VERSION=$app_version
  check_out "$tag" || fail "The clone $HOME_DIR cannot move to $tag: nothing was deployed."
  upgrade_database "$previous"

  if start_release "${tag#v}" && wait_until_answers "${tag#v}"; then
    echo "$tag" > "$DEPLOYED"
    echo "Deployed $tag."
    return 0
  fi

  echo "$tag does not answer after ${PROBE_SECONDS}s." >&2
  roll_back "$previous"
  fail "The deployment of $tag failed: see docker compose -p novelrealm logs api."
}

main "$@"
