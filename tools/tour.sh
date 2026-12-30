#!/usr/bin/env bash
# Walks the emulator through steps and puts a picture of each into one sheet.
#   tools/tour.sh out.png "press 540 1403" "sleep 1" shot "scroll down" shot ..
set -u
cd "$(dirname "$0")/.."
out=$1; shift
dir=$(mktemp -d); n=0
adb="${ANDROID_HOME:-$HOME/android-sdk}/platform-tools/adb -s emulator-5554"
# Opening an app through the tool brings its keyboard back.
$adb shell ime set com.google.android.inputmethod.latin/com.android.inputmethod.latin.LatinIME > /dev/null
for s in "$@"; do
  case "$s" in
    shot) n=$((n + 1)); $adb exec-out screencap -p > "$dir/$(printf %02d $n).png" ;;
    sleep*) $s ;;
    # The device tool types through a keyboard of its own; this goes through the one people use.
    say\ *) $adb shell input text "'$(printf %s "${s#say }" | sed 's/ /%s/g')'" ;;
    *) tools/ad $s > /dev/null 2>"$dir/err" || { echo "failed: $s"; head -3 "$dir/err"; } ;;
  esac
done
montage "$dir"/*.png -resize 540x -tile "${COLS:-3}x" -geometry +8+8 -background '#888' "$out"
rm -r "$dir"
tools/log.sh | tail -4
