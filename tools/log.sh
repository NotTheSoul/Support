#!/usr/bin/env bash
# What the app logged on the emulator, and where it crashed if it did.
adb="${ANDROID_HOME:-$HOME/android-sdk}/platform-tools/adb -s emulator-5554"
$adb logcat -d -b main,crash | grep -v "Access denied" | grep -E "[EWIF] (support|libc) *:|DEBUG   : +#0|DEBUG   : (signal|Abort)|JNI DETECTED" | cut -c1-300 | tail -40
