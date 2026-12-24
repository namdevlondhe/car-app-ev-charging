#!/usr/bin/env bash
# Records docs/demo.gif on an Android Automotive emulator with the templates host (a Play Store AAOS image, e.g.
# system-images;android-35-ext15;android-automotive-playstore;x86_64). The stock AAOS images have no templates
# host and cannot show Car App Library apps.
#
# Uses live OpenStreetMap data around central Oslo (the emulator's location is set to it). Set the car's distance
# unit first if you want kilometres: Settings > System > Units > Distance.
#
#   scripts/record_demo.sh [serial]      # default emulator-5554; needs ffmpeg
set -euo pipefail
cd "$(dirname "$0")/.."

SERIAL=${1:-emulator-5554}
[[ $SERIAL == emulator-* ]] || { echo "Refusing to run on $SERIAL: emulators only." >&2; exit 1; }
A=(adb -s "$SERIAL")
PKG=dev.namdev.charging
"${A[@]}" shell pm list features | grep -q android.software.car.templates_host ||
    { echo "$SERIAL has no templates host: use a Play Store AAOS image." >&2; exit 1; }

USER_ID=$("${A[@]}" shell am get-current-user | tr -d '\r')
# The main display: port 0 (an automotive emulator may also have a cluster display).
DISPLAY_ID=$("${A[@]}" shell dumpsys SurfaceFlinger --display-id | awk '/port=0/ {print $2; exit}')

./gradlew -q :app-automotive:assembleRelease
"${A[@]}" install -r app-automotive/build/outputs/apk/release/app-automotive-release.apk >/dev/null
# A clean start: no saved chargers, no filter, permissions granted up front.
"${A[@]}" shell pm clear --user "$USER_ID" "$PKG" >/dev/null
for permission in android.permission.ACCESS_FINE_LOCATION android.permission.ACCESS_COARSE_LOCATION \
    android.car.permission.CAR_ENERGY; do
    "${A[@]}" shell pm grant --user "$USER_ID" "$PKG" "$permission"
done
"${A[@]}" shell cmd location set-location-enabled true --user "$USER_ID"
"${A[@]}" emu geo fix 10.7522 59.9139 >/dev/null

tap() { "${A[@]}" shell input tap "$1" "$2"; sleep "${3:-2.5}"; }

"${A[@]}" shell "rm -f /data/local/tmp/demo.mp4"
"${A[@]}" shell "screenrecord --display-id $DISPLAY_ID --bit-rate 6000000 --time-limit 60 /data/local/tmp/demo.mp4" &
RECORDER=$!
sleep 1.5

"${A[@]}" shell monkey -p "$PKG" -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1
sleep 2
"${A[@]}" emu geo fix 10.7522 59.9139 >/dev/null # a fresh fix once the app listens
sleep 4
tap 860 120          # Filter
tap 300 212 1.5      # Rapid charging only
tap 40 120 4         # back: rapid sites only
tap 250 380 3.5      # the second site
tap 733 624 2        # Save
tap 40 120 2.5       # back to the map
tap 980 120 3.5      # Saved chargers
tap 40 120 3         # back
sleep 1

# Stop the recorder on the device (killing the local adb process would leave it running to the time limit).
"${A[@]}" shell pkill -INT screenrecord || true
wait "$RECORDER" 2>/dev/null || true
sleep 1
TMP=$(mktemp -d)
"${A[@]}" pull /data/local/tmp/demo.mp4 "$TMP/demo.mp4" >/dev/null
ffmpeg -loglevel error -y -i "$TMP/demo.mp4" \
    -vf "fps=12,scale=800:-1:flags=lanczos,split[a][b];[a]palettegen=max_colors=128[p];[b][p]paletteuse=dither=bayer:bayer_scale=4" \
    docs/demo.gif
rm -r "$TMP"
ls -la docs/demo.gif
