#!/usr/bin/env bash
# Tests of the tasks of tools/tasks, run straight from their files the way mise runs them, in a copy of the repository
# with a fake Android SDK under a path with spaces and a fake HOME: no network, and nothing of this clone is touched.
# Each scenario runs under a bound, so that a wait that never ends fails the test instead of hanging it.
set -uo pipefail

source_root=$(cd -- "$(dirname -- "${BASH_SOURCE[0]}")/../../.." && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
failures=0

check() {
  local name=$1 expected_code=$2 expected_text=$3 code=$4 output=$5

  if [ "$code" != "$expected_code" ] || ! grep -qF -- "$expected_text" <<<"$output"; then
    echo "FAIL $name: exit $code (expected $expected_code), output:"
    printf '%s\n' "$output" | sed 's/^/  /'
    failures=$((failures + 1))
  else
    echo "ok $name"
  fi
}

# A copy of what the tasks read: the tasks, the commit hooks installer and .env.example, in a git repository.
repo="$work/repo"
mkdir -p "$repo/tools/ci/commits" "$repo/apps/mobile"
cp -R "$source_root/tools/tasks" "$repo/tools/tasks"
cp "$source_root/tools/ci/commits/install.sh" "$repo/tools/ci/commits/"
printf 'JWT_SECRET=\nGOOGLE_CLIENT_ID=\nGOOGLE_CLIENT_SECRET=\n' >"$repo/.env.example"
git -C "$repo" init -q
tasks="$repo/tools/tasks"

# A fake SDK under a path with spaces, every package of the app in it: an adb with no device, an emulator that fails.
home="$work/home"
sdk="$work/android sdk"
mkdir -p "$home/.android/avd" "$sdk/platform-tools" "$sdk/emulator" "$sdk/platforms/android-36.1" "$sdk/build-tools/36.0.0"
touch "$home/.android/avd/NovelRealm.ini"
printf '#!/bin/sh\necho "adb: no devices/emulators found" >&2\nexit 1\n' >"$sdk/platform-tools/adb"
printf '#!/bin/sh\necho "PANIC: Unknown AVD name [$2]"\nexit 1\n' >"$sdk/emulator/emulator"
chmod +x "$sdk/platform-tools/adb" "$sdk/emulator/emulator"
run() {
  HOME="$home" ANDROID_HOME="$sdk" timeout "$@" 2>&1
}

output=$(usage_timeout=20 run 30 bash "$tasks/app/emulator")
check 'app:emulator ends the wait of an emulator that stops, with its output' 1 'PANIC: Unknown AVD name [NovelRealm]' "$?" "$output"

output=$(AVD=Other run 10 bash "$tasks/app/emulator")
check 'app:emulator says how to create a virtual device that does not exist' 1 'No virtual device Other: mise dev:setup' "$?" "$output"

output=$(run 10 bash "$tasks/app/run")
check 'app:run reaches adb under an SDK path with spaces, which finds no device' 1 'No device' "$?" "$output"

output=$(run 20 bash "$tasks/app/logs")
check 'app:logs says that the app does not run' 1 'The app does not run' "$?" "$output"

port=$(((RANDOM % 10000) + 40000))
output=$(DEBUG_PORT=$port usage_timeout=3 run 20 bash "$tasks/api/debugger")
check 'api:debugger gives up on a debugger that never answers' 1 'does not answer after 3s' "$?" "$output"

output=$(run 60 bash "$tasks/dev/setup" </dev/null)
check 'dev:setup without a terminal skips what it would ask for' 0 'Skipped: no terminal to ask' "$?" "$output"
[ ! -f "$repo/.env" ]
check 'dev:setup without a terminal writes no .env' 0 '' "$?" ''

output=$(usage_yes=true run 60 bash "$tasks/dev/setup" </dev/null)
check 'dev:setup --yes takes every step' 0 'core.hooksPath = tools/ci/commits/git-hooks' "$?" "$output"
grep -qE '^JWT_SECRET=.{32,}$' "$repo/.env"
check 'dev:setup --yes writes a .env with a random JWT secret' 0 '' "$?" ''
grep -qF "sdk.dir=$sdk" "$repo/apps/mobile/local.properties"
check 'dev:setup points apps/mobile/local.properties at the SDK' 0 '' "$?" ''

output=$(run 60 bash "$tasks/dev/doctor")
check 'dev:doctor fails on an empty Google client, and says why' 1 'The API stops at startup without them' "$?" "$output"

echo "$failures failure(s)"
[ "$failures" -eq 0 ]
