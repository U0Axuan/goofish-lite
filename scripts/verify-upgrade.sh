#!/usr/bin/env bash
set -euo pipefail
# Handle only the stock launcher ANR on the disposable CI emulator.
# Never dismiss failures from this app or other processes.
dismiss_launcher_anr() {
    adb shell uiautomator dump /sdcard/launcher-window.xml >/dev/null || return 0
    adb exec-out cat /sdcard/launcher-window.xml > "$RUNNER_TEMP/launcher-window.xml"
    grep -Fq "Pixel Launcher" "$RUNNER_TEMP/launcher-window.xml" || return 0
    local point
    point=$(python3 - "$RUNNER_TEMP/launcher-window.xml" <<'PYCODE'
import re, sys, xml.etree.ElementTree as ET
try:
    root = ET.parse(sys.argv[1])
except ET.ParseError:
    sys.exit(0)
if any("Pixel Launcher isn’t responding" in n.get("text","").replace("'", "’") for n in root.iter("node")):
    for node in root.iter("node"):
        if node.get("resource-id") == "android:id/aerr_close" and node.get("package") == "android":
            x,y,r,b = map(int, re.findall(r"\d+", node.get("bounds")))
            print((x+r)//2, (y+b)//2)
            break
PYCODE
    )
    if [[ -n "$point" ]]; then
        echo "Closing stock Pixel Launcher ANR on test emulator"
        adb shell input tap $point
        sleep 2
    fi
}
adb shell input keyevent KEYCODE_HOME
sleep 5
dismiss_launcher_anr
old="$RUNNER_TEMP/goofish-lite-v0.17.0.apk"
curl --fail --location --retry 3 --connect-timeout 20 --output "$old" 'https://github.com/U0Axuan/goofish-lite/releases/download/v0.17.0/Goofish-Lite-v0.17.0.apk'
 "$ANDROID_HOME/build-tools/36.0.0/apksigner" verify --print-certs "$old" | grep -F "certificate SHA-256 digest: 6fdeeaa7f9e40867d901e8f8f8fe0cece05106ea3458a184925c68c7830d5304"
python3 scripts/check-apk-size.py "$old" app/build/outputs/apk/release/app-release.apk
adb install "$old"
adb shell dumpsys package io.github.u0axuan.goofishlite > "$RUNNER_TEMP/beta-installed.txt"
grep -Eq 'versionCode=25([[:space:]]|$)' "$RUNNER_TEMP/beta-installed.txt"
# Never uninstall: Android itself checks signing identity and version ordering.
adb install -r app/build/outputs/apk/release/app-release.apk
adb shell dumpsys package io.github.u0axuan.goofishlite > "$RUNNER_TEMP/stable-installed.txt"
grep -Eq 'versionCode=26([[:space:]]|$)' "$RUNNER_TEMP/stable-installed.txt"
grep -Fq 'versionName=0.17.1' "$RUNNER_TEMP/stable-installed.txt"
echo "Signed stable to stable in-place installation verified"
dismiss_launcher_anr
mkdir -p ui-captures
adb shell am force-stop io.github.u0axuan.goofishlite
adb shell am start -W -n io.github.u0axuan.goofishlite/.MainActivity | tee "$RUNNER_TEMP/cold.txt"
grep -q "Status: ok" "$RUNNER_TEMP/cold.txt"
# Exercise the optimized release itself, in addition to the debug UI suite.
for attempt in {1..6}; do
    sleep 2
    adb shell uiautomator dump /sdcard/release-window.xml >/dev/null || continue
    adb exec-out cat /sdcard/release-window.xml > "$RUNNER_TEMP/release-window.xml"
    if grep -Fq 'Pixel Launcher' "$RUNNER_TEMP/release-window.xml"; then
        dismiss_launcher_anr
        continue
    fi
    if grep -Fq 'package="io.github.u0axuan.goofishlite"' "$RUNNER_TEMP/release-window.xml" &&
       grep -Fq '首页' "$RUNNER_TEMP/release-window.xml"; then
        adb exec-out screencap -p > ui-captures/RELEASE.png
        echo "Optimized release home rendered"
        break
    fi
done
if [[ ! -s ui-captures/RELEASE.png ]]; then
adb exec-out screencap -p > ui-captures/RELEASE-FAILED.png
adb logcat -b crash -d -t 100 || true
adb shell dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' || true
echo "Optimized app did not render its home screen" >&2
exit 1
fi
gradle :app:connectedDebugAndroidTest --max-workers=2 --no-parallel --stacktrace
adb pull /sdcard/Pictures/GoofishTests/. ui-captures/
for name in HOME SEARCH FAVORITES MESSAGES PROFILE LISTING LARGE SKU WATCH COMPARE ENGLISH LICENSE DROPS ALERTS UNDO PREVIEW ACTIONS PICKS VARIANT INBOX TIMELINE SELLER SELLREVIEW; do test -s "ui-captures/$name.png"; done
