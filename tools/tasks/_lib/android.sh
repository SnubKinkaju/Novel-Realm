# The Android SDK and the devices of the app tasks and of dev:setup. Sourced, never run.
# shellcheck shell=bash

# ANDROID_HOME when set, else where Android Studio and dev:setup put the SDK.
if [ -n "${ANDROID_HOME:-}" ]; then
  sdk=$ANDROID_HOME
elif [ "$(uname -s)" = Darwin ]; then
  sdk="$HOME/Library/Android/sdk"
else
  sdk="$HOME/Android/Sdk"
fi
export ANDROID_HOME=$sdk

adb="$sdk/platform-tools/adb"
avd=${AVD:-NovelRealm}
app_id=com.novelrealm.mobile
# In step with compileSdk in apps/mobile/app/build.gradle.kts.
sdk_packages=('platform-tools' 'platforms;android-36.1' 'build-tools;36.0.0')
case "$(uname -m)" in
  arm64 | aarch64) system_image='system-images;android-36.1;google_apis;arm64-v8a' ;;
  *) system_image='system-images;android-36.1;google_apis;x86_64' ;;
esac

booted() {
  [ "$("$adb" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ]
}

# The `android` command of the cmdline-tools, without the usage data it would send to Google.
android_cli() {
  "$sdk/cmdline-tools/latest/bin/android" --no-metrics --sdk="$sdk" "$@"
}

# Downloads the cmdline-tools Google lists as latest for this system, checked against the SHA-1 Google lists with it.
install_cmdline_tools() {
  local system work listing
  case "$(uname -s)" in
    Linux) system=linux ;;
    Darwin) system=mac ;;
    *) fail "No Android cmdline-tools for $(uname -s)." ;;
  esac

  work=$(mktemp -d)
  listing=$(curl -fsSL https://dl.google.com/android/repository/repository2-3.xml)
  local entry
  entry=$(node -e '
    const xml = require("fs").readFileSync(0, "utf8")
    const block = /<remotePackage path="cmdline-tools;latest">([\s\S]*?)<\/remotePackage>/.exec(xml)?.[1] ?? ""
    const archive = [...block.matchAll(/<archive>([\s\S]*?)<\/archive>/g)].map((m) => m[1]).find((a) => a.includes(`commandlinetools-${process.argv[1]}-`))
    if (!archive) process.exit(1)
    console.log(/<checksum[^>]*>([0-9a-f]+)</.exec(archive)[1], /<url>([^<]+)</.exec(archive)[1])
  ' "$system" <<<"$listing") || fail "Could not find the cmdline-tools for $system in Google's repository."

  local checksum=${entry%% *} file=${entry#* }
  curl -fsSL -o "$work/tools.zip" "https://dl.google.com/android/repository/$file"
  local actual
  actual=$( (command -v sha1sum >/dev/null && sha1sum "$work/tools.zip" || shasum -a 1 "$work/tools.zip") | cut -d' ' -f1)
  [ "$actual" = "$checksum" ] || fail "The cmdline-tools download does not match its checksum."
  unzip -q "$work/tools.zip" -d "$work"
  mkdir -p "$sdk/cmdline-tools"
  rm -rf "$sdk/cmdline-tools/latest"
  mv "$work/cmdline-tools" "$sdk/cmdline-tools/latest"
  rm -rf "$work"
}

install_sdk_packages() {
  local package
  [ -x "$sdk/cmdline-tools/latest/bin/android" ] || install_cmdline_tools

  for package in "$@"; do
    android_cli sdk install "$package"
  done
}

create_avd() {
  echo no | "$sdk/cmdline-tools/latest/bin/avdmanager" create avd -n "$avd" -k "$system_image" -d pixel_8 >/dev/null
  # A hardware keyboard, the GPU of the host and room for the app and Google services.
  sed -i.bak -e 's/^hw.keyboard=.*/hw.keyboard=yes/' -e 's/^hw.gpu.enabled=.*/hw.gpu.enabled=yes/' -e 's/^hw.ramSize=.*/hw.ramSize=4G/' \
    "$HOME/.android/avd/$avd.avd/config.ini"
  rm -f "$HOME/.android/avd/$avd.avd/config.ini.bak"
}

avd_exists() {
  [ -f "$HOME/.android/avd/$avd.ini" ]
}
