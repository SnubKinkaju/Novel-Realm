#!/usr/bin/env bats
# Tests of mise deps:outdated, run from its file the way mise runs it, in a copy of the tasks with a small version
# catalog and API build. A fake curl serves the maven-metadata.xml files recorded from Google Maven, Maven Central and
# the Gradle Plugin Portal under fixtures/maven-metadata/, by host and path, and fails on any other URL; a fake mise
# and a fake npm answer for the tools and the web packages; fake Gradle wrappers record a start. No network.
#
#   bats tools/tasks/_test        (mise tools:test runs it)
# shellcheck disable=SC2154 # bats sets BATS_TEST_DIRNAME, BATS_TEST_TMPDIR, output and status.

bats_require_minimum_version 1.5.0

setup() {
  local source_root

  source_root=$(cd -- "$BATS_TEST_DIRNAME/../../.." && pwd)
  export REPO="$BATS_TEST_TMPDIR/repo"
  export BIN="$BATS_TEST_TMPDIR/bin"
  export FIXTURES="$BATS_TEST_DIRNAME/fixtures/maven-metadata"
  export GRADLE_STARTED="$BATS_TEST_TMPDIR/gradle-started"
  export PATH="$BIN:$PATH"

  mkdir -p "$REPO/tools" "$REPO/apps/mobile/gradle" "$REPO/apps/api" "$BIN"
  cp -R "$source_root/tools/tasks" "$REPO/tools/tasks"
  fake_catalog
  fake_api_build
  fake_tools
}

# Covers the inline table and string forms, a version shared by two libraries, a library the BOM versions, a
# pre-release with a stable release since, a plugin with no stable release, and a library no repository knows.
fake_catalog() {
  cat > "$REPO/apps/mobile/gradle/libs.versions.toml" << 'EOF'
[versions]
agp = "9.1.1"
coreKtx = "1.19.1"
securityCrypto = "1.1.0-alpha06"
okhttp = "4.12.0"
detekt = "2.0.0-alpha.7"
unpublished = "1.0.0"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-security-crypto = { module = "androidx.security:security-crypto", version.ref = "securityCrypto" }
okhttp = { group = "com.squareup.okhttp3", name = "okhttp", version.ref = "okhttp" }
okhttp-logging = { group = "com.squareup.okhttp3", name = "logging-interceptor", version.ref = "okhttp" }
okhttp-pinned = "com.squareup.okhttp3:okhttp:5.5.1"
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
example = { group = "org.example", name = "example", version.ref = "unpublished" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
detekt = { id = "dev.detekt", version.ref = "detekt" }
EOF
}

# A plugin and a library with a written version, one without, and a quoted argument that looks like coordinates.
fake_api_build() {
  cat > "$REPO/apps/api/build.gradle" << 'EOF'
plugins {
	id 'java'
	id 'org.springframework.boot' version '4.1.3'
}

dependencies {
	implementation 'org.springframework.boot:spring-boot-starter-webmvc'
	implementation 'org.springframework.modulith:spring-modulith-api:2.1.3'
}

tasks.named('test') {
	jvmArgs '-agentlib:jdwp=transport=dt_socket,server=y,suspend=n,address=*:5005'
}
EOF
}

fake_tools() {
  local wrapper

  fake_program "$BIN/curl" << 'EOF'
for url; do :; done
file="$FIXTURES/${url#https://}"
[ -f "$file" ] || exit 22
cat "$file"
EOF
  fake_program "$BIN/mise" << 'EOF'
echo "mise $*: jactionlint  2.7.0  2.7.0  2.7.1  2.7.1"
EOF
  fake_program "$BIN/npm" << 'EOF'
echo "npm $* in ${PWD##*/}: vite  8.0.16  8.4.1  8.4.1"
exit 1
EOF

  for wrapper in "$BIN/gradle" "$REPO/apps/mobile/gradlew" "$REPO/apps/api/gradlew"; do
    fake_program "$wrapper" << 'EOF'
touch "$GRADLE_STARTED"
EOF
  done
}

# Writes an executable shell script from the body given on stdin.
fake_program() {
  local path=$1

  {
    echo '#!/bin/sh'
    cat
  } > "$path"

  chmod +x "$path"
}

outdated() {
  timeout 30 bash "$REPO/tools/tasks/deps/outdated"
}

@test "deps:outdated lists the newer stable versions of the catalog and the API build, from recorded metadata" {
  run -0 outdated

  [[ $output =~ agp\ +9\.1\.1\ +9\.5\.3\ +com\.android\.application ]]
  [[ $output =~ okhttp\ +4\.12\.0\ +5\.5\.1\ +com\.squareup\.okhttp3:okhttp ]]
  [[ $output =~ org\.springframework\.boot\ +4\.1\.3\ +4\.2\.0\ +org\.springframework\.boot ]]
  [[ $output =~ spring-modulith-api\ +2\.1\.3\ +2\.2\.0\ +org\.springframework\.modulith:spring-modulith-api ]]
  [[ $output != *logging-interceptor* ]]
  [[ $output != *jdwp* ]]
}

@test "deps:outdated takes a stable release over its own pre-release, and leaves the pre-releases out" {
  run -0 outdated

  [[ $output =~ securityCrypto\ +1\.1\.0-alpha06\ +1\.1\.0\ +androidx\.security:security-crypto ]]
  [[ $output != *9.6.0-alpha* && $output != *1.20.0* && $output != *2.2.0-RC* ]]
  [[ $output == *'    2 up to date.'* ]]
  [[ $output == *'No stable release yet: detekt.'* ]]
  [[ $output == *'Not found, or no network: unpublished.'* ]]
}

@test "deps:outdated shows mise outdated and npm outdated in apps/web, and starts no Gradle" {
  mkdir -p "$REPO/apps/web/node_modules"

  run -0 outdated

  [[ $output == *'  mise outdated --bump: jactionlint  2.7.0'* ]]
  [[ $output == *'  npm outdated in web: vite  8.0.16'* ]]
  [[ ! -e $GRADLE_STARTED ]]
}

@test "deps:outdated skips the web packages until they are installed" {
  run -0 outdated

  [[ $output == *'Skipped: apps/web/node_modules is missing (npm install in apps/web).'* ]]
}
