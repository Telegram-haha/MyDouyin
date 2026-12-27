#!/usr/bin/env bash
set -euo pipefail

WORKSPACE="${GITHUB_WORKSPACE:-$PWD}"
APK="$WORKSPACE/MantingDrama/app/build/outputs/apk/debug/app-debug.apk"
if [ ! -s "$APK" ]; then
  APK="$(find "$WORKSPACE/MantingDrama/app/build/outputs/apk" -type f -name '*.apk' -print -quit 2>/dev/null || true)"
fi
test -s "$APK"

adb_cmd() {
  timeout 35s adb "$@"
}

echo "Installing Manting TV APK (up to 120 seconds; non-streaming mode for older emulator compatibility)..."
adb_cmd wait-for-device
adb_cmd install -r --no-streaming "$APK"
adb_cmd logcat -c

echo "Cold-starting the app..."
adb_cmd shell am start -W -n com.manting.drama/.MainActivity
sleep 5
pid="$(adb_cmd shell pidof com.manting.drama | tr -d '\r' || true)"
test -n "$pid"

echo "Exercising remote-control navigation in one bounded adb session..."
for key in 22 21 20; do
  adb_cmd shell input keyevent "$key"
  sleep 1
done
sleep 2

echo "Checking app process and activity..."
pid="$(adb_cmd shell pidof com.manting.drama | tr -d '\r' || true)"
test -n "$pid"
activity_state="$(adb_cmd shell dumpsys activity activities | grep -E 'mResumedActivity|topResumedActivity' | head -n 2 || true)"
printf '%s\n' "$activity_state"
if ! printf '%s' "$activity_state" | grep -q 'com.manting.drama'; then
  echo "Manting app is no longer the resumed activity after DPAD navigation"
  adb_cmd logcat -d -t 1500 > /tmp/manting-navigation-failure-logcat.txt || true
  tail -n 160 /tmp/manting-navigation-failure-logcat.txt || true
  exit 1
fi

echo "Applying Android low-memory trim..."
adb_cmd shell am send-trim-memory com.manting.drama RUNNING_LOW
sleep 2
pid="$(adb_cmd shell pidof com.manting.drama | tr -d '\r' || true)"
test -n "$pid"

echo "Testing force-stop and cold restart..."
adb_cmd shell am force-stop com.manting.drama
sleep 2
adb_cmd shell am start -W -n com.manting.drama/.MainActivity
sleep 4
pid="$(adb_cmd shell pidof com.manting.drama | tr -d '\r' || true)"
test -n "$pid"

adb_cmd logcat -d -t 2500 > /tmp/manting-logcat.txt
if grep -E "FATAL EXCEPTION|ANR in com.manting.drama|Process:[ ]com.manting.drama" /tmp/manting-logcat.txt; then
  echo "Android 9 emulator smoke test detected a crash or ANR"
  exit 1
fi

echo "Android 9 emulator install, cold-start, DPAD, low-memory trim and restart smoke test passed"
