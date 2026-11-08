#!/usr/bin/env bash
# usage: scripts/smoke.sh   (emulator/device attached, debug APK installed)
set -euo pipefail
PKG=com.open.snaptube.debug; ACT=$PKG/com.open.snaptube.MainActivity
share() { adb shell am start -a android.intent.action.SEND -t text/plain --es android.intent.extra.TEXT "$1" -n $ACT >/dev/null; }
ui()    { MSYS_NO_PATHCONV=1 adb exec-out cat /sdcard/smoke-ui.xml 2>/dev/null; }
dump()  { MSYS_NO_PATHCONV=1 adb shell uiautomator dump /sdcard/smoke-ui.xml >/dev/null 2>&1; }
tap_text() { # tap center of first node whose text == $1
  dump
  local b; b=$(ui | grep -o "text=\"$1\"[^>]*bounds=\"\[[0-9,]*\]\[[0-9,]*\]\"" | head -1 | grep -o '\[[0-9,]*\]\[[0-9,]*\]')
  [[ -n "$b" ]] || { echo "FAIL: no '$1' on screen"; exit 1; }
  local x1 y1 x2 y2; IFS=',][' read -r _ x1 y1 _ x2 y2 _ <<<"$(echo "$b" | tr -d ' ')"
  adb shell input tap $(( (x1+x2)/2 )) $(( (y1+y2)/2 ))
}
wait_log() { # $1 regex, $2 timeout s
  for _ in $(seq 1 "$2"); do adb logcat -d -s DownloadWorker MediaStorePublisher | grep -Eq "$1" && return 0; sleep 1; done
  echo "FAIL: log '$1' not seen in $2s"; adb logcat -d -s DownloadWorker WM-WorkerWrapper | tail -20; exit 1; }

adb logcat -c; adb shell am force-stop $PKG
share "https://www.youtube.com/watch?v=jNQXAC9IVRw"; sleep 8
dump; ui | grep -q 'text="https://www.youtube.com/watch' || { echo "FAIL: shared URL not shown"; exit 1; }
tap_text "Download"
wait_log "published .*Download/OpenSnaptube" 180
echo "PASS: youtube video"
MSYS_NO_PATHCONV=1 adb shell ls /sdcard/Download/OpenSnaptube | head
