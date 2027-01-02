#!/usr/bin/env bash
set -euo pipefail
gradle :app:connectedDebugAndroidTest --max-workers=2 --no-parallel --stacktrace
adb pull /sdcard/Pictures/GoofishTests ui-captures
for name in HOME SEARCH FAVORITES MESSAGES PROFILE LISTING LARGE SKU WATCH COMPARE ENGLISH LICENSE DROPS ALERTS UNDO PREVIEW ACTIONS PICKS VARIANT INBOX TIMELINE SELLER SELLREVIEW; do test -s "ui-captures/$name.png"; done
old="$RUNNER_TEMP/goofish-lite-v0.16.0.apk"
curl --fail --location --retry 3 --connect-timeout 20 --output "$old" 'https://github.com/U0Axuan/goofish-lite/releases/download/v0.16.0/Goofish-Lite-v0.16.0.apk'
 "$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs "$old" | grep -F "certificate SHA-256 digest: 6fdeeaa7f9e40867d901e8f8f8fe0cece05106ea3458a184925c68c7830d5304"
adb install "$old"
adb shell dumpsys package io.github.u0axuan.goofishlite > "$RUNNER_TEMP/beta-installed.txt"
grep -Eq 'versionCode=24([[:space:]]|$)' "$RUNNER_TEMP/beta-installed.txt"
# Never uninstall: Android itself checks signing identity and version ordering.
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell dumpsys package io.github.u0axuan.goofishlite > "$RUNNER_TEMP/stable-installed.txt"
grep -Eq 'versionCode=25([[:space:]]|$)' "$RUNNER_TEMP/stable-installed.txt"
grep -Fq 'versionName=0.17.0' "$RUNNER_TEMP/stable-installed.txt"
echo "Signed stable to stable in-place installation verified"
adb shell am force-stop io.github.u0axuan.goofishlite
adb shell am start -W -n io.github.u0axuan.goofishlite/.MainActivity | tee "$RUNNER_TEMP/cold.txt"
grep -q "Status: ok" "$RUNNER_TEMP/cold.txt"
