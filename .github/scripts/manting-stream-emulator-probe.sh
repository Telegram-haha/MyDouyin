#!/usr/bin/env bash
set -euo pipefail

# This is a technical compatibility probe only. A passing stream is not, by itself,
# proof of third-party redistribution or embedding rights.
STREAM_URL="https://dwamdstream102.akamaized.net/hls/live/2015525/dwstream102/master.m3u8"
CHANNEL_NAME="DW English"

adb_cmd() { timeout 120s adb "$@"; }

echo "Testing official DW English HLS on the Android 9 / 768 MB emulator..."
adb_cmd shell am force-stop com.manting.drama || true
adb_cmd logcat -c
adb_cmd shell am start -W -n com.manting.drama/.PlaybackActivity \
  --es url "$STREAM_URL" \
  --es title "$CHANNEL_NAME" \
  --es content_type live
sleep 40

LOG="$(adb_cmd logcat -d -s MantingPlaybackTest:I MantingPlaybackTest:E)"
printf '%s\n' "$LOG"
if printf '%s\n' "$LOG" | grep -q 'MANTING_STREAM_RENDERED'; then
  echo "MANTING_STREAM_RESULT=PASS"
  echo "Android 9 emulator decoded and rendered the DW HLS stream."
else
  echo "::warning::MANTING_STREAM_RESULT=FAIL_OR_UNAVAILABLE — no rendered-frame signal; source will NOT be added to the playable catalogue."
  if printf '%s\n' "$LOG" | grep -q 'MANTING_STREAM_ERROR'; then
    echo "The player reported a media/network error."
  else
    echo "No prepared/rendered event was observed before timeout."
  fi
fi

adb_cmd shell am force-stop com.manting.drama || true
adb_cmd shell am start -W -n com.manting.drama/.MainActivity
sleep 3
