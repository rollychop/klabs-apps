#!/usr/bin/env bash
# Runs each test on a booted emulator, then prints the app's own report and small screenshots into the log.
set -u
PKG=in.klabs.dualtest
OUT=dualtest-results
mkdir -p "$OUT"
sudo apt-get install -y -qq ffmpeg > /dev/null 2>&1

shot() {
  adb exec-out screencap -p > "$OUT/$1.png"
  picture "$1" "$OUT/$1.png"
}

# The build log is the only output some machines can read, so each picture is also printed there as text.
picture() {
  ffmpeg -y -loglevel error -i "$2" -frames:v 1 -vf scale=270:-2 -q:v 8 "$OUT/$1.jpg" < /dev/null
  echo "PICTURE $1 $(base64 -w0 "$OUT/$1.jpg")"
}

run() { # name, seconds to wait, extras
  local name=$1 wait=$2
  shift 2
  adb shell am force-stop $PKG
  adb shell am start -W -n $PKG/app.klabs.dualtest.MainActivity "$@"
  sleep 12
  shot "$name-during"
  for _ in $(seq "$wait"); do
    sleep 1
    [ "$(adb shell dumpsys window | grep -c 'mCurrentFocus.*dualtest')" = 0 ] && break
    adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
    adb shell cat /sdcard/ui.xml | grep -q "Last result" && break
  done
  shot "$name-after"
}

adb install -r apps/dualtest/build/outputs/apk/debug/dualtest-debug.apk
adb shell am start -W -n $PKG/app.klabs.dualtest.MainActivity
sleep 5
shot first-open
for p in CAMERA RECORD_AUDIO WRITE_EXTERNAL_STORAGE; do adb shell pm grant $PKG android.permission.$p 2> /dev/null; done

run direct 40 --es run direct
run takes 180 --es run takes --ei seconds 8
run both-window 90 --es run both --es layout SMALL_WINDOW --ei seconds 20

# Tapping Stop twice must end the recording cleanly and be named in the report. One tap must not.
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/app.klabs.dualtest.MainActivity --es run both --es layout SIDE_BY_SIDE --ei seconds 60
sleep 12
adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
read -r x1 y1 x2 y2 < <(adb shell cat /sdcard/ui.xml | grep -o 'text="Stop early"[^>]*' | grep -o 'bounds="[^"]*"' | grep -o '[0-9]*' | xargs)
tap="input tap $(((${x1:-0} + ${x2:-0}) / 2)) $(((${y1:-0} + ${y2:-0}) / 2))"
adb shell "$tap"
sleep 1
shot stop-tapped-once
sleep 6
adb shell "$tap; sleep 1; $tap"
sleep 12
shot stop-tapped

# Leaving the app mid-recording must still leave a playable file.
adb shell am force-stop $PKG
adb shell am start -W -n $PKG/app.klabs.dualtest.MainActivity --es run both --ei seconds 60
sleep 20
adb shell input keyevent HOME
sleep 8

echo "===== REPORT"
adb shell run-as $PKG cat files/report.txt | tee "$OUT/report.txt"
echo "===== FILES"
adb shell ls -l /sdcard/Movies/TwoCameraTest /sdcard/Movies
for f in $(adb shell ls /sdcard/Movies/TwoCameraTest | tr -d '\r'); do
  adb pull "/sdcard/Movies/TwoCameraTest/$f" "$OUT/$f" > /dev/null
  ffprobe -v error -show_entries stream=codec_type,codec_name,width,height,duration -of compact "$OUT/$f"
  # Measured outside the app, so a mistake in the app's own check shows up. First and second half apart.
  half=$(ffprobe -v error -show_entries format=duration -of csv=p=0 "$OUT/$f" | awk '{print $1 / 2}')
  echo "first half:$(ffmpeg -hide_banner -t "$half" -i "$OUT/$f" -vn -af volumedetect -f null - 2>&1 < /dev/null | grep -oE 'm(ean|ax)_volume.*' | xargs)"
  echo "second half:$(ffmpeg -hide_banner -ss "$half" -i "$OUT/$f" -vn -af volumedetect -f null - 2>&1 < /dev/null | grep -oE 'm(ean|ax)_volume.*' | xargs)"
  ffmpeg -y -loglevel error -ss 5 -i "$OUT/$f" -frames:v 1 "$OUT/$f.png" < /dev/null
  picture "$f" "$OUT/$f.png"
done
adb logcat -d | grep -E "AndroidRuntime|DualTest" | tail -40
grep -q "PHONE" "$OUT/report.txt" || { echo "FAILED: no report"; exit 1; }
