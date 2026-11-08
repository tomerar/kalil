#!/usr/bin/env bash
# T092 performance check on a connected phone (USB debugging on). Budgets (docs/stack.md):
# cold start < 1.5 s, Today ready < 300 ms after launch. Usage: scripts/perf.sh [app id]
set -euo pipefail
APP="${1:-app.kalil}"
ACTIVITY="$APP/app.kalil.MainActivity"
for i in 1 2 3 4 5; do
  adb shell am force-stop "$APP"
  adb shell 'echo 3 > /proc/sys/vm/drop_caches' 2>/dev/null || true
  t=$(adb shell am start -W -n "$ACTIVITY" | awk '/TotalTime/ {print $2}')
  echo "cold start #$i: ${t} ms"
  sleep 2
done
echo "Budget: < 1500 ms. Today-ready: open Today and run 'adb logcat -d | grep -i \"Displayed $APP\"'."
