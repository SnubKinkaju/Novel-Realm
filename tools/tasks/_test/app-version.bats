#!/usr/bin/env bats
# Use real tags and trees, with just the published GitHub asset names supplied by a fixture.
# shellcheck disable=SC2154 # bats supplies the test directories and output.

bats_require_minimum_version 1.5.0

setup() {
  export TASK="$BATS_TEST_DIRNAME/../release/app-version"
  export ASSETS="$BATS_TEST_TMPDIR/assets"
  export PATH="$BATS_TEST_TMPDIR/bin:$PATH"

  mkdir -p "$ASSETS" "$BATS_TEST_TMPDIR/bin" "$BATS_TEST_TMPDIR/repo"
  cd "$BATS_TEST_TMPDIR/repo" || return 1
  git init -q
  git config user.name "Release test"
  git config user.email "release@example.org"
  git config commit.gpgsign false
  git config tag.gpgsign false
  git commit --allow-empty -qm initial
  cat > "$BATS_TEST_TMPDIR/bin/gh" << 'SH'
#!/bin/sh
cat "$ASSETS/$3"
SH
  chmod +x "$BATS_TEST_TMPDIR/bin/gh"
}

publish_apk() {
  git tag "v$1"
  echo "novel-realm-$1.apk" > "$ASSETS/v$1"
}

change_file() {
  local path=$1
  local parent

  parent=$(dirname -- "$path")
  mkdir -p "$parent"
  echo "changed" >> "$path"
  git add -- "$path"
  git commit -qm change
}

expect_build() {
  run -0 bash "$TASK" 1.11.0
  [[ $output == *$'app_changed=true\napp_version=1.11.0' ]]
}

@test "the first release and a release without a verifiable previous APK build one" {
  expect_build
  git tag v1.9.0
  echo 'novel-realm-1.9.0.apk.sha256' > "$ASSETS/v1.9.0"
  expect_build
  git tag v1.10.0
  expect_build
}

@test "server, docs, Markdown and test changes retain the newest reachable APK across skipped releases" {
  publish_apk 1.8.0
  change_file apps/api/README.md
  publish_apk 1.9.0
  change_file apps/mobile/app/src/main/README.MD
  change_file apps/mobile/app/src/androidTest/Install.kt
  change_file apps/mobile/app/src/testFixtures/Fake.kt
  change_file apps/mobile/app/src/test/UpdateTest.kt
  git tag v1.10.0
  touch "$ASSETS/v1.10.0"
  change_file apps/api/src/main/Server.java

  run -0 bash "$TASK" 1.11.0
  [[ $output == $'app_changed=false\napp_version=1.9.0' ]]
}

@test "a change since the APK counts even when the most recent tag already had it" {
  publish_apk 1.9.0
  change_file apps/mobile/app/src/main/AndroidManifest.xml
  git tag v1.10.0
  touch "$ASSETS/v1.10.0"

  expect_build
}

@test "the contract, release profiles, version catalog, shrinker and packaging task each ship" {
  local path version=0

  for path in apps/api/openapi.json apps/mobile/app/src/release/generated/baselineProfiles/baseline-prof.txt \
    apps/mobile/gradle/libs.versions.toml apps/mobile/app/proguard-rules.pro apps/mobile/app/build.gradle.kts \
    tools/tasks/app/release; do
    publish_apk "1.9.$version"
    change_file "$path"
    expect_build
    version=$((version + 1))
  done
}

@test "an unreachable release cannot displace the newest APK on this history" {
  publish_apk 1.9.0
  change_file apps/mobile/app/src/main/AndroidManifest.xml
  publish_apk 1.10.0
  change_file apps/api/src/main/Server.java
  publish_apk 2.0.0
  git checkout -q --detach v1.10.0

  run -0 bash "$TASK" 1.11.0
  [[ $output == $'app_changed=false\napp_version=1.10.0' ]]
}

@test "removing a shipped file builds an APK and restoring it returns to the released tree" {
  local path=apps/mobile/app/src/main/res/values/strings.xml

  change_file "$path"
  publish_apk 1.10.0
  git rm -q -- "$path"
  git commit -qm deletion
  expect_build

  git restore --source=v1.10.0 --staged --worktree -- "$path"
  git commit -qm restoration
  run -0 bash "$TASK" 1.11.0
  [[ $output == $'app_changed=false\napp_version=1.10.0' ]]
}
