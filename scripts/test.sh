#!/usr/bin/env bash
# Runs every test: logic on this computer, screens on an emulator.
# The screen tests clear the launcher's settings, so they never run on a real phone.
set -euo pipefail
cd "$(dirname "$0")/.."
adb=$(command -v adb || echo "$HOME/Android/Sdk/platform-tools/adb")
emulator=$("$adb" devices | awk '$1 ~ /^emulator-/ && $2 == "device" {print $1; exit}')
if [ -z "$emulator" ]; then
    echo "Start an emulator first. The screen tests never run on a real phone." >&2
    exit 1
fi

./gradlew testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest --console=plain --quiet
echo "Logic tests and lint passed."

"$adb" -s "$emulator" install -r -t app/build/outputs/apk/debug/app-debug.apk >/dev/null
"$adb" -s "$emulator" install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk >/dev/null
report=$(mktemp)
trap 'rm -f "$report"' EXIT
"$adb" -s "$emulator" shell am instrument -w io.github.alexdtt.elsewhere.test/androidx.test.runner.AndroidJUnitRunner | tee "$report"
grep -q "^OK (" "$report" # am instrument always exits with 0, so check its report.
