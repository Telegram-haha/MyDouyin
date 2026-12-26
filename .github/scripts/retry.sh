#!/usr/bin/env bash
# Retry transient CI commands a bounded number of times; never loop forever.
set -uo pipefail
max_attempts="${MANTING_RETRY_ATTEMPTS:-3}"
delay="${MANTING_RETRY_DELAY_SECONDS:-8}"
if ! [[ "$max_attempts" =~ ^[1-5]$ ]]; then
  echo "MANTING_RETRY_ATTEMPTS must be between 1 and 5" >&2; exit 2
fi
if [ "$#" -lt 2 ]; then
  echo "Usage: retry.sh <attempts> <command> [args...]" >&2; exit 2
fi
max_attempts="$1"; shift
if ! [[ "$max_attempts" =~ ^[1-5]$ ]]; then echo "attempts must be 1..5" >&2; exit 2; fi
attempt=1
while true; do
  echo "::group::Manting command attempt $attempt/$max_attempts"
  "$@"
  status=$?
  echo "::endgroup::"
  if [ "$status" -eq 0 ]; then exit 0; fi
  if [ "$attempt" -ge "$max_attempts" ]; then
    echo "Command failed after $attempt bounded attempts (exit $status)." >&2
    exit "$status"
  fi
  wait=$((delay * attempt))
  echo "Attempt $attempt failed (exit $status); retrying in ${wait}s..." >&2
  sleep "$wait"
  attempt=$((attempt + 1))
done
