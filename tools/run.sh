#!/usr/bin/env bash
# Builds, installs and opens the app on the emulator (never on a phone), then shows what it logged.
#   tools/run.sh [--mock] [seconds to wait]
set -euo pipefail
cd "$(dirname "$0")/.."
adb="${ANDROID_HOME:-$HOME/android-sdk}/platform-tools/adb -s emulator-5554"
out=support id=dev.support.blood
if [ "${1:-}" = --mock ]; then out=mock id=dev.support.blood.mock; tools/apk.sh --mock | tail -1; shift; else tools/apk.sh | tail -1; fi
$adb install -r "build/$out.apk" | tail -1
$adb logcat -c
tools/ad open $id --relaunch > /dev/null 2>&1 || true
sleep "${1:-4}"
tools/log.sh
