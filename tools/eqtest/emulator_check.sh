#!/usr/bin/env bash
# Run on a booted emulator. Records, after each thing a person might do, whether the effect is still attached.
set -u
PKG=in.klabs.eqtest
OUT=eqtest-results
mkdir -p "$OUT"
n=0

snap() {
  n=$((n + 1))
  local f
  f="$OUT/$(printf '%02d' $n)-$1"
  adb exec-out screencap -p > "$f.png"
  adb shell dumpsys media.audio_flinger > "$f.audio.txt"
  adb shell dumpsys activity services "$PKG" > "$f.service.txt"
  {
    echo "== $n $1"
    echo "process: $(adb shell pidof $PKG || echo none)"
    echo "foreground: $(grep -o 'isForeground=[a-z]*' "$f.service.txt" | head -1)"
    grep -i -E 'effects? (on|for) session|Effect ID|- name:|Session State Registered|^\s+[0-9]+\s+[0-9]{3}\s' "$f.audio.txt" | head -30
    adb shell run-as $PKG cat files/log.txt | tail -6
  } | tee -a "$OUT/summary.txt"
}

adb install -r apps/eqtest/build/outputs/apk/debug/eqtest-debug.apk
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS

for mode in PHONE_EQ PHONE_DP PER_APP; do
  adb shell am force-stop $PKG
  adb shell run-as $PKG rm -f files/log.txt
  adb shell am start -W -n $PKG/app.klabs.eqtest.MainActivity --es mode $mode --ez tone true
  sleep 10
  snap "$mode-started"
  # A run where the app never came up must fail, not pass with empty results.
  adb shell run-as $PKG grep -q "service started" files/log.txt || { echo "FAILED: $mode did not start"; exit 1; }
  adb shell input keyevent HOME
  sleep 5
  snap "$mode-home"
  adb shell input keyevent SLEEP
  sleep 90
  snap "$mode-screen-off-90s"
  adb shell input keyevent WAKEUP
  adb shell wm dismiss-keyguard
  sleep 3
  adb shell input keyevent APP_SWITCH
  sleep 3
  snap "$mode-recents"
  size=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1)
  w=${size%x*}
  h=${size#*x}
  adb shell input swipe $((w / 2)) $((h / 2)) $((w / 2)) $((h / 20)) 150
  sleep 10
  snap "$mode-swiped-away"
  adb shell run-as $PKG kill -9 "$(adb shell pidof $PKG | tr -d '\r')"
  sleep 10
  snap "$mode-after-process-killed"
  adb reboot
  adb wait-for-device
  until [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 3; done
  sleep 45
  adb shell input keyevent WAKEUP
  adb shell wm dismiss-keyguard
  sleep 3
  snap "$mode-after-restart"
done
