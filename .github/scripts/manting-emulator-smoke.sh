#!/usr/bin/env bash
set -euo pipefail
WORKSPACE="${GITHUB_WORKSPACE:-$PWD}"
APK="$WORKSPACE/MantingDrama/app/build/outputs/apk/debug/app-debug.apk"
if [ ! -s "$APK" ]; then
  APK="$(find "$WORKSPACE/MantingDrama/app/build/outputs/apk" -type f -name '*.apk' -print -quit 2>/dev/null || true)"
fi
test -s "$APK"
timeout 180s adb wait-for-device
adb install -r "$APK"
adb logcat -c
timeout 30s adb shell am start -n com.manting.drama/.MainActivity
sleep 8
pid="$(timeout 10s adb shell pidof com.manting.drama | tr -d '\r' || true)"
test -n "$pid"
adb shell input keyevent 22
adb shell input keyevent 21
# Exercise the app-owned navigation path; MusicActivity is intentionally not exported.
adb shell input keyevent 20
adb shell input keyevent 20
adb shell input keyevent 20
adb shell input keyevent 66
sleep 5
music_pid="$(timeout 10s adb shell pidof com.manting.drama | tr -d '\r' || true)"
test -n "$music_pid"
adb shell dumpsys activity activities | grep -q 'com.manting.drama/.MusicActivity'
adb shell am send-trim-memory com.manting.drama RUNNING_LOW || true
sleep 2
adb shell dumpsys meminfo com.manting.drama > /tmp/manting-meminfo.txt
adb shell am force-stop com.manting.drama
sleep 2
timeout 30s adb shell am start -n com.manting.drama/.MainActivity
for attempt in $(seq 1 15); do
  pid="$(timeout 10s adb shell pidof com.manting.drama | tr -d '\r' || true)"
  [ -n "$pid" ] && break
  sleep 2
done
test -n "$pid"
sleep 5
adb logcat -d -t 5000 > /tmp/manting-logcat.txt
if grep -E "FATAL EXCEPTION|ANR in com.manting.drama|Process:[ ]com.manting.drama" /tmp/manting-logcat.txt; then
  echo "Android 9 emulator smoke test detected a crash or ANR"
  exit 1
fi
echo "Android 9 emulator cold-start, DPAD, MusicActivity, memory-trim and restart smoke test passed"
cat /tmp/manting-meminfo.txt
