#!/usr/bin/env bats
# Tests of app:bench (tools/tasks/app/bench) in a copy of the repository with one commit, budgets of two journeys and
# a fake adb: a phone whose battery, kind, installs and instrumentations the tests set. The fake adb writes what it is
# asked to a log, and its `pull` hands back the results of the fixtures the test wrote: no device, no Gradle.
#
#   bats tools/tasks/_test        (mise tools:test runs it)
# shellcheck disable=SC2154 # bats sets BATS_TEST_DIRNAME, BATS_TEST_TMPDIR, output and status.

bats_require_minimum_version 1.5.0

setup() {
  local source_root

  source_root=$(cd -- "$BATS_TEST_DIRNAME/../../.." && pwd)
  export REPO="$BATS_TEST_TMPDIR/repo"
  export SDK="$BATS_TEST_TMPDIR/android sdk"
  export LOG="$BATS_TEST_TMPDIR/adb.log"
  export RESULTS="$BATS_TEST_TMPDIR/results"
  export NOVELREALM_BENCH_EMAIL=reader@example.test
  export NOVELREALM_BENCH_PASSWORD=secret
  export LEVEL=80 STATUS=3 TEMPERATURE=300 SAVER=0 QEMU='' INSTALL=Success DEXOPT=speed-profile

  mkdir -p "$REPO/tools" "$REPO/apps/mobile/baselineprofile" "$SDK/platform-tools" "$RESULTS"
  cp -R "$source_root/tools/tasks" "$REPO/tools/tasks"
  fake_budgets
  git -C "$REPO" init -q
  git -C "$REPO" add -A
  git -C "$REPO" -c user.name=test -c user.email=test@example.test commit -q -m 'test: start'
  git -C "$REPO" tag v1.3.0
  fake_adb
  fake_apks
}

# Two journeys of two classes: an opening with a budget of 33 ms and a scroll of 17 ms.
fake_budgets() {
  cat > "$REPO/apps/mobile/baselineprofile/budgets.json" << 'EOF'
{
  "regression": { "percent": 20, "minimumMs": 2 },
  "jank": { "percent": 5, "minFrames": 60 },
  "journeys": {
    "navigation.NavigationBenchmark#openProfile": { "gfxFrameTime99thPercentileMs": 33 },
    "scroll.ScrollBenchmark#scrollLibrary": { "gfxFrameTime99thPercentileMs": 17 }
  }
}
EOF
}

# A phone as the environment describes it; `pull` copies RESULTS/<class>.<n>.json for the nth run of the class. An
# instrumentation reads the standard input to its end, as adb does.
fake_adb() {
  cat > "$SDK/platform-tools/adb" << 'EOF'
#!/bin/sh
[ "$1" = -s ] && shift 2
echo "$*" >> "$LOG"
case "$*" in
  devices) printf 'List of devices attached\nPHONE1\tdevice\n' ;;
  get-state) echo device ;;
  'shell getprop ro.kernel.qemu') echo "$QEMU" ;;
  'shell getprop ro.product.model') echo 'Test Phone' ;;
  'shell dumpsys battery') printf '  level: %s\n  status: %s\n  temperature: %s\n' "$LEVEL" "$STATUS" "$TEMPERATURE" ;;
  'shell settings get global low_power') echo "$SAVER" ;;
  'shell dumpsys package com.novelrealm.mobile') echo "      arm64: [status=$DEXOPT] [reason=install-dm]" ;;
  'shell am instrument'*) cat > /dev/null ;;
  install*app-release*) echo "$INSTALL" ;;
  install*) echo Success ;;
  pull*)
    class=$(grep -o 'class [^ ]*' "$LOG" | tail -n 1 | sed 's/^class com.novelrealm.baselineprofile.[a-z]*.//; s/#.*//')
    count=$(grep -c "class com.novelrealm.baselineprofile.[a-z]*.$class" "$LOG")
    [ -f "$RESULTS/$class.$count.json" ] && cp "$RESULTS/$class.$count.json" "$3" ;;
  *) ;;
esac
EOF
  chmod +x "$SDK/platform-tools/adb"
}

# The release with its profile and the two APKs of the benchmark, as files: the fake adb installs anything.
fake_apks() {
  mkdir -p "$BATS_TEST_TMPDIR/release/assets/art-profile" "$BATS_TEST_TMPDIR/bench"
  touch "$BATS_TEST_TMPDIR/release/assets/art-profile/baseline.prof"
  (cd "$BATS_TEST_TMPDIR/release" && zip -q -r ../app-release.apk assets)
  touch "$BATS_TEST_TMPDIR/bench/app-benchmarkRelease.apk"
  touch "$BATS_TEST_TMPDIR/bench/baselineprofile-benchmarkRelease.apk"
}

# The results of the nth run of a test class: the P99 of its journey.
result() {
  local class=$1 journey=$2 run=$3 p99=$4

  cat > "$RESULTS/${class##*.}.$run.json" << EOF
{"benchmarks": [{"className": "com.novelrealm.baselineprofile.$class", "name": "$journey", "metrics": {
  "gfxFrameTotalCount": {"median": 40, "runs": [40, 40, 40]},
  "gfxFrameTime99thPercentileMs": {"median": $p99, "runs": [$p99, $p99, $p99]}}}]}
EOF
}

bench() {
  ANDROID_HOME="$SDK" ANDROID_SERIAL='' timeout 60 bash "$REPO/tools/tasks/app/bench" "$@"
}

bench_with_apks() {
  usage_apk="$BATS_TEST_TMPDIR/app-release.apk" usage_bench_apks="$BATS_TEST_TMPDIR/bench" bench "$@"
}

@test "app:bench refuses a battery under 50 %, and says why" {
  LEVEL=30 run -1 bench_with_apks

  [[ $output == *'The battery is at 30 %: charge it above 50 %, then unplug the charger.'* ]]
}

@test "app:bench refuses a phone on its charger" {
  STATUS=2 run -1 bench_with_apks

  [[ $output == *'The phone is on its charger (battery status 2)'* ]]
}

@test "app:bench refuses a warm battery" {
  TEMPERATURE=362 run -1 bench_with_apks

  [[ $output == *'The battery is at 36.2 °C: let it cool below 35 °C.'* ]]
}

@test "app:bench refuses battery saver" {
  SAVER=1 run -1 bench_with_apks

  [[ $output == *'Battery saver is on'* ]]
}

@test "app:bench refuses an emulator unless --emulator says so, and --emulator on a phone" {
  QEMU=1 run -1 bench_with_apks

  [[ $output == *'PHONE1 is an emulator: pass --emulator'* ]]

  usage_emulator=true run -1 bench_with_apks

  [[ $output == *'PHONE1 is not an emulator: leave --emulator out'* ]]
}

@test "app:bench asks for the account of the journeys" {
  NOVELREALM_BENCH_PASSWORD='' run -1 bench_with_apks

  [[ $output == *'Set NOVELREALM_BENCH_EMAIL and NOVELREALM_BENCH_PASSWORD'* ]]
}

@test "app:bench refuses a release without its profile, and never uninstalls the app adb refuses to replace" {
  : > "$BATS_TEST_TMPDIR/empty"
  (cd "$BATS_TEST_TMPDIR" && zip -q bare.apk empty)
  usage_apk="$BATS_TEST_TMPDIR/bare.apk" usage_bench_apks="$BATS_TEST_TMPDIR/bench" run -1 bench

  [[ $output == *'carries no baseline profile at assets/art-profile/baseline.prof'* ]]

  INSTALL='Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE: signatures do not match]' run -1 bench_with_apks

  [[ $output == *'adb refused the release, and the installed app stays as it was'* ]]
  run ! grep -q 'uninstall com.novelrealm.mobile$' "$LOG"
}

@test "app:bench passes journeys within their budgets, and writes the summary of the tag" {
  result navigation.NavigationBenchmark openProfile 1 30
  result scroll.ScrollBenchmark scrollLibrary 1 12

  run -0 bench_with_apks

  [[ $output == *'Profile: compiled at install (status=speed-profile).'* ]]
  [[ $output == *'Every journey holds.'* ]]
  grep -q 'NavigationBenchmark.openProfile (3 runs, no before)' "$REPO/.cache/agents/bench/v1.3.0/summary.txt"
  grep -q '"device": "Test Phone"' "$REPO/.cache/agents/bench/v1.3.0/medians.json"
  run ! grep -q 'service call window' "$LOG"
}

@test "app:bench runs a journey over its budget again, and passes when the second run holds" {
  result navigation.NavigationBenchmark openProfile 1 46
  result navigation.NavigationBenchmark openProfile 2 31
  result scroll.ScrollBenchmark scrollLibrary 1 12

  run -0 bench_with_apks

  [[ $output == *'Second run of the 1 journeys that offend'* ]]
  [[ $output == *'passed on its rerun: NavigationBenchmark.openProfile'* ]]
  run -0 grep -c 'class com.novelrealm.baselineprofile.scroll' "$LOG"

  [[ $output == 1 ]]
}

@test "app:bench fails a journey over its budget on both runs, and says by how much" {
  result navigation.NavigationBenchmark openProfile 1 46
  result navigation.NavigationBenchmark openProfile 2 44
  result scroll.ScrollBenchmark scrollLibrary 1 12

  run -1 bench_with_apks

  [[ $output == *'FAIL NavigationBenchmark.openProfile: gfxFrameTime99thPercentileMs 44.0 over the budget of 33'* ]]
}

@test "app:bench fails a regression of more than 20 % on the earlier run of the same phone" {
  result navigation.NavigationBenchmark openProfile 1 20
  result scroll.ScrollBenchmark scrollLibrary 1 10
  usage_base='' run -0 bench_with_apks
  git -C "$REPO" -c user.name=test -c user.email=test@example.test commit -q --allow-empty -m 'test: next'
  : > "$LOG"
  result navigation.NavigationBenchmark openProfile 1 30
  result navigation.NavigationBenchmark openProfile 2 29

  run -1 bench_with_apks

  [[ $output == *'compared with '*'/bench/v1.3.0'* ]]
  [[ $output == *'gfxFrameTime99thPercentileMs 29.0, +45 % on 20.0'* ]]
}

@test "app:bench on an emulator skips the battery, turns task snapshots off and checks regressions only" {
  result navigation.NavigationBenchmark openProfile 1 90
  result navigation.NavigationBenchmark openProfile 2 90
  result scroll.ScrollBenchmark scrollLibrary 1 40

  QEMU=1 LEVEL=10 STATUS=2 usage_emulator=true run -0 bench_with_apks

  [[ $output == *'Every journey holds.'* ]]
  [[ -f "$REPO/.cache/agents/bench/emulator-v1.3.0/summary.txt" ]]
  grep -q 'service call window 137 i32 0' "$LOG"
  grep -q 'androidx.benchmark.suppressErrors EMULATOR' "$LOG"
}
