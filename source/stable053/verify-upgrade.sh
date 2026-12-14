#!/usr/bin/env bash
set -euo pipefail
gradle :app:connectedDebugAndroidTest --max-workers=2 --no-parallel --stacktrace
old="$RUNNER_TEMP/goofish-lite-v0.5.3-beta1.apk"
curl --fail --location --retry 3 --connect-timeout 20 --output "$old" 'https://github.com/U0Axuan/goofish-lite/releases/download/v0.5.3-beta1/Goofish-Lite-v0.5.3-beta1.apk'
echo "1c28c37acf37a12b1f783193352e3edf23738611d08eae6e87d416fe908123f0  $old" | sha256sum --check
adb install "$old"
adb shell dumpsys package io.github.u0axuan.goofishlite > "$RUNNER_TEMP/beta-installed.txt"
grep -Eq 'versionCode=8([[:space:]]|$)' "$RUNNER_TEMP/beta-installed.txt"
# Never uninstall: Android itself checks signing identity and version ordering.
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell dumpsys package io.github.u0axuan.goofishlite > "$RUNNER_TEMP/stable-installed.txt"
grep -Eq 'versionCode=9([[:space:]]|$)' "$RUNNER_TEMP/stable-installed.txt"
grep -Fq 'versionName=0.5.3' "$RUNNER_TEMP/stable-installed.txt"
echo "Signed beta to stable in-place installation verified"
