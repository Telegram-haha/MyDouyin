#!/usr/bin/env bash
set -euo pipefail

WORKSPACE="${GITHUB_WORKSPACE:-$PWD}"
APK="$WORKSPACE/MantingDrama/app/build/outputs/apk/debug/app-debug.apk"
if [ ! -s "$APK" ]; then
  APK="$(find "$WORKSPACE/MantingDrama/app/build/outputs/apk" -type f -name '*.apk' -print -quit 2>/dev/null || true)"
fi
test -s "$APK"

# The low-RAM Android 9 emulator can be slow during package installation.
# Give install a longer bounded window, while keeping routine adb calls short.
adb_cmd() {
  local limit="${ADB_TIMEOUT_SECONDS:-30}"
  timeout "${limit}s" adb "$@"
}

wait_for_app() {
  local tries="${1:-20}"
  local pid=""
  for ((i=0; i<tries; i++)); do
    pid="$(adb_cmd shell pidof com.manting.drama 2>/dev/null | tr -d '\r' || true)"
    if [ -n "$pid" ]; then
      echo "Manting process started: $pid"
      return 0
    fi
    sleep 1
  done
  echo "Manting process did not start within ${tries}s"
  adb_cmd logcat -d -t 1200 > /tmp/manting-start-failure-logcat.txt || true
  tail -n 160 /tmp/manting-start-failure-logcat.txt || true
  return 1
}

echo "Waiting for Android 9 emulator..."
ADB_TIMEOUT_SECONDS=60 adb_cmd wait-for-device

echo "Installing Manting TV APK (bounded 150-second allowance for slow 768 MB emulator)..."
ADB_TIMEOUT_SECONDS=150 adb_cmd install -r --no-streaming "$APK"
adb_cmd logcat -c

echo "Cold-starting the app without blocking on ActivityManager's -W wait..."
adb_cmd shell am force-stop com.manting.drama || true
adb_cmd shell am start -n com.manting.drama/.MainActivity
wait_for_app 25

echo "Exercising bounded remote-control navigation..."
for key in 22 21 20; do
  ADB_TIMEOUT_SECONDS=15 adb_cmd shell input keyevent "$key"
done

echo "Checking app process and resumed activity..."
wait_for_app 5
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
wait_for_app 5

echo "Testing force-stop and cold restart..."
adb_cmd shell am force-stop com.manting.drama
sleep 2
adb_cmd shell am start -n com.manting.drama/.MainActivity
wait_for_app 25

adb_cmd logcat -d -t 2500 > /tmp/manting-logcat.txt
if grep -E "FATAL EXCEPTION|ANR in com.manting.drama|Process:[ ]com.manting.drama" /tmp/manting-logcat.txt; then
  echo "Android 9 emulator smoke test detected a crash or ANR"
  exit 1
fi

echo "Android 9 emulator install, cold-start, DPAD, low-memory trim and restart smoke test passed"
